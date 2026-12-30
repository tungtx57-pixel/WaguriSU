package com.sukisu.nova.shizuku;

import com.sukisu.nova.shizuku.IGhostlockCallback;
import com.sukisu.nova.shizuku.IGhostlockStatusCallback;

interface IGhostlockUserService {
    void destroy() = 16777114;

    void runExploit(
        int primaryCpu,
        int consumerCpu,
        boolean safeMode,
        boolean forceAttack,
        in byte[] profileBlob,
        @nullable String debugDir,
        String nativeLibDir,
        IGhostlockCallback callback,
        IGhostlockStatusCallback statusCallback
    ) = 1;

    // Runs a rootless exploit runner binary (e.g. libdirtywrap.so from the
    // manager's native lib dir) as the shell user and streams its combined
    // output to callback.
    void runProcess(
        in String[] cmd,
        in String[] env,
        String dir,
        IGhostlockCallback callback
    ) = 2;
}
