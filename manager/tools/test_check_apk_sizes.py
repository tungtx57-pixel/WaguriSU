"""Offline CLI tests with synthetic file metadata; no APKs or builds needed."""

import unittest
from contextlib import redirect_stderr, redirect_stdout
from io import StringIO
from pathlib import Path
from stat import S_IFDIR, S_IFREG
from types import SimpleNamespace
from unittest.mock import patch

from check_apk_sizes import main


class BudgetTests(unittest.TestCase):
    def setUp(self):
        self.args = []
        self.files = {}
        for i, abi in enumerate(("arm64-v8a", "armeabi-v7a", "riscv64", "x86_64")):
            name = f"example {i}.apk"
            self.args.extend(["--" + abi, name])
            self.files[Path(name)] = SimpleNamespace(
                st_mode=S_IFREG, st_dev=1, st_ino=i + 1, st_size=12_500_000
            )

    def invoke(self, args):
        out, err = StringIO(), StringIO()
        with patch("check_apk_sizes.stat", side_effect=self.files.__getitem__):
            with redirect_stdout(out), redirect_stderr(err):
                try:
                    code = main(args)
                except SystemExit as exc:
                    code = exc.code
        return code, out.getvalue(), err.getvalue()

    def invalid(self, args):
        code, out, err = self.invoke(args)
        self.assertEqual(code, 2)
        self.assertFalse(out)
        self.assertTrue(err)

    def test_strict_budget(self):
        for total, expected, message in (
            (49_999_999, 0, "PASS: additional bytes allowed: 0"),
            (50_000_000, 1, "FAIL: minimum reduction (bytes): 1"),
            (50_000_001, 1, "FAIL: minimum reduction (bytes): 2"),
        ):
            with self.subTest(total=total):
                self.files[Path(self.args[1])].st_size = total - 37_500_000
                code, out, err = self.invoke(self.args)
                self.assertEqual(code, expected, err)
                self.assertIn(f"Total: {total} bytes", out)
                self.assertIn(message, out)

    def test_individual_lengths(self):
        for size, info in enumerate(self.files.values(), 1):
            info.st_size = size
        code, out, err = self.invoke(self.args)
        self.assertEqual(code, 0, err)
        for size, flag in enumerate(self.args[::2], 1):
            self.assertIn(f"{flag[2:]}: {size} bytes", out)
        self.assertIn("Total: 10 bytes", out)

    def test_missing_and_repeated_flags(self):
        for i in range(0, len(self.args), 2):
            with self.subTest(flag=self.args[i]):
                self.invalid(self.args[:i] + self.args[i + 2:])
                self.invalid(self.args + self.args[i:i + 2])
        self.invalid(self.args[:-2] + ["--x86", self.args[-1]])

    def test_reused_file_and_alias(self):
        self.invalid(self.args[:-1] + [self.args[1]])
        self.files[Path(self.args[-1])] = self.files[Path(self.args[1])]
        self.invalid(self.args)

    def test_invalid_files(self):
        info = self.files[Path(self.args[-1])]
        self.files[Path("bundle.zip")] = info
        self.invalid(self.args[:-1] + ["bundle.zip"])
        info.st_size = 0
        self.invalid(self.args)
        info.st_size, info.st_mode = 4096, S_IFDIR
        self.invalid(self.args)

    def test_missing_file(self):
        with patch("check_apk_sizes.stat", side_effect=FileNotFoundError("missing")):
            with redirect_stderr(StringIO()), self.assertRaises(SystemExit) as result:
                main(self.args)
        self.assertEqual(result.exception.code, 2)


if __name__ == "__main__":
    unittest.main()
