#include <cstdint>
#include <jni.h>

#include <algorithm>
#include <cerrno>
#include <csignal>
#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>

#include <fcntl.h>
#include <sys/ioctl.h>
#include <sys/syscall.h>
#include <sys/types.h>
#include <sys/wait.h>
#include <termios.h>
#include <unistd.h>

#include "logging.h"

extern char **environ;

namespace {

std::string jstringToStdString(JNIEnv *env, jstring value) {
    if (value == nullptr) {
        return {};
    }
    const char *chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) {
        return {};
    }
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

std::vector<std::string> jobjectArrayToStrings(JNIEnv *env, jobjectArray array) {
    std::vector<std::string> result;
    if (array == nullptr) {
        return result;
    }
    const jsize length = env->GetArrayLength(array);
    result.reserve(static_cast<size_t>(std::max(0, length)));
    for (jsize i = 0; i < length; ++i) {
        auto item = static_cast<jstring>(env->GetObjectArrayElement(array, i));
        if (item != nullptr) {
            result.push_back(jstringToStdString(env, item));
            env->DeleteLocalRef(item);
        }
    }
    return result;
}

void configurePtyTermios(int fd) {
    struct termios tios{};
    if (tcgetattr(fd, &tios) == 0) {
#ifdef IUTF8
        tios.c_iflag |= IUTF8;
#endif
        tios.c_iflag |= ICRNL;
        tios.c_iflag &= ~(IXON | IXOFF);
        tios.c_lflag |= (ECHO | ECHOE | ECHOK | ICANON | ISIG | IEXTEN);
        tios.c_oflag |= (OPOST | ONLCR);
        tios.c_cc[VERASE] = 0x7F;
        tcsetattr(fd, TCSANOW, &tios);
    }
}

void closeInheritedFds(int maxFd) {
#ifdef __NR_close_range
    if (syscall(__NR_close_range, 3U, ~0U, 0U) == 0) {
        return;
    }
#endif
    const int limit = std::clamp(maxFd, 64, 16384);
    for (int fd = 3; fd < limit; ++fd) {
        close(fd);
    }
}

} // namespace

extern "C"
JNIEXPORT jint JNICALL
Java_com_sukisu_nova_Natives_createPtySubprocess(
    JNIEnv *env,
    jobject,
    jstring cmd,
    jstring cwd,
    jobjectArray args,
    jobjectArray envVars,
    jint rows,
    jint cols,
    jintArray processIdOut
) {
    if (cmd == nullptr || processIdOut == nullptr || env->GetArrayLength(processIdOut) < 1) {
        return -1;
    }

    const std::string cmdStr = jstringToStdString(env, cmd);
    if (cmdStr.empty()) {
        return -1;
    }
    const std::string cwdStr = jstringToStdString(env, cwd);
    const std::vector<std::string> argStrings = jobjectArrayToStrings(env, args);
    const std::vector<std::string> envStrings = jobjectArrayToStrings(env, envVars);

    // Pre-build argv and envp before fork() so the child performs zero heap allocations.
    std::vector<char *> argv;
    argv.reserve(argStrings.size() + 2);
    argv.push_back(const_cast<char *>(cmdStr.c_str()));
    for (const auto &arg : argStrings) {
        argv.push_back(const_cast<char *>(arg.c_str()));
    }
    argv.push_back(nullptr);

    std::vector<char *> envp;
    const bool hasCustomEnv = !envStrings.empty();
    if (hasCustomEnv) {
        envp.reserve(envStrings.size() + 1);
        for (const auto &entry : envStrings) {
            envp.push_back(const_cast<char *>(entry.c_str()));
        }
        envp.push_back(nullptr);
    }

    const int ptm = open("/dev/ptmx", O_RDWR | O_CLOEXEC);
    if (ptm < 0) {
        LOGE("pty: open(/dev/ptmx) failed: %s", strerror(errno));
        return -1;
    }

    char slaveName[128]{};
    if (grantpt(ptm) != 0 || unlockpt(ptm) != 0 || ptsname_r(ptm, slaveName, sizeof(slaveName)) != 0) {
        LOGE("pty: setup failed: %s", strerror(errno));
        close(ptm);
        return -1;
    }

    configurePtyTermios(ptm);

    struct winsize ws{};
    ws.ws_row = static_cast<unsigned short>(std::clamp(static_cast<int>(rows), 1, 500));
    ws.ws_col = static_cast<unsigned short>(std::clamp(static_cast<int>(cols), 1, 500));
    ws.ws_xpixel = 0;
    ws.ws_ypixel = 0;
    ioctl(ptm, TIOCSWINSZ, &ws);

    const long openMax = sysconf(_SC_OPEN_MAX);
    const int maxFd = openMax > 0 ? static_cast<int>(std::min(openMax, 16384L)) : 4096;
    const char *cwdPtr = cwdStr.empty() ? nullptr : cwdStr.c_str();
    const bool isAbsoluteCmd = !cmdStr.empty() && cmdStr[0] == '/';

    const pid_t pid = fork();
    if (pid < 0) {
        LOGE("pty: fork failed: %s", strerror(errno));
        close(ptm);
        return -1;
    }

    if (pid == 0) {
        sigset_t signals;
        sigfillset(&signals);
        sigprocmask(SIG_UNBLOCK, &signals, nullptr);
        for (int sig = 1; sig < NSIG; ++sig) {
            signal(sig, SIG_DFL);
        }

        close(ptm);
        if (setsid() < 0) {
            _exit(125);
        }

        const int pts = open(slaveName, O_RDWR);
        if (pts < 0) {
            _exit(126);
        }

        ioctl(pts, TIOCSCTTY, 0);
        configurePtyTermios(pts);
        ioctl(pts, TIOCSWINSZ, &ws);

        dup2(pts, STDIN_FILENO);
        dup2(pts, STDOUT_FILENO);
        dup2(pts, STDERR_FILENO);
        if (pts > STDERR_FILENO) {
            close(pts);
        }

        closeInheritedFds(maxFd);

        if (cwdPtr != nullptr && chdir(cwdPtr) != 0) {
            (void) chdir("/");
        }

        if (hasCustomEnv) {
            if (isAbsoluteCmd) {
                execve(cmdStr.c_str(), argv.data(), envp.data());
            } else {
                environ = envp.data();
                execvp(cmdStr.c_str(), argv.data());
            }
        } else {
            execvp(cmdStr.c_str(), argv.data());
        }
        _exit(127);
    }

    const jint childPid = static_cast<jint>(pid);
    env->SetIntArrayRegion(processIdOut, 0, 1, &childPid);
    return static_cast<jint>(ptm);
}

extern "C"
JNIEXPORT void JNICALL
Java_com_sukisu_nova_Natives_setPtyWindowSize(
    JNIEnv *,
    jobject,
    jint ptmFd,
    jint rows,
    jint cols
) {
    if (ptmFd < 0) {
        return;
    }
    struct winsize ws{};
    ws.ws_row = static_cast<unsigned short>(std::clamp(static_cast<int>(rows), 1, 500));
    ws.ws_col = static_cast<unsigned short>(std::clamp(static_cast<int>(cols), 1, 500));
    ws.ws_xpixel = 0;
    ws.ws_ypixel = 0;
    ioctl(ptmFd, TIOCSWINSZ, &ws);
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_sukisu_nova_Natives_waitForPtyProcess(
    JNIEnv *,
    jobject,
    jint pid
) {
    if (pid <= 0) {
        return INT32_MIN;
    }
    int status = 0;
    pid_t result;
    do {
        result = waitpid(static_cast<pid_t>(pid), &status, 0);
    } while (result < 0 && errno == EINTR);

    if (result < 0) {
        return INT32_MIN;
    }
    if (WIFEXITED(status)) {
        return static_cast<jint>(WEXITSTATUS(status));
    }
    if (WIFSIGNALED(status)) {
        return static_cast<jint>(-WTERMSIG(status));
    }
    return INT32_MIN;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_sukisu_nova_Natives_killPtyProcess(
    JNIEnv *,
    jobject,
    jint pid,
    jint signal
) {
    if (pid <= 0) {
        return -EINVAL;
    }
    const int sig = signal > 0 ? static_cast<int>(signal) : SIGTERM;
    if (kill(-static_cast<pid_t>(pid), sig) == 0) {
        return 0;
    }
    if (kill(static_cast<pid_t>(pid), sig) == 0) {
        return 0;
    }
    return -errno;
}
