"""Check the combined file lengths of four separate APKs without opening them."""

import argparse
from os import stat
from pathlib import Path
from stat import S_ISREG

ABIS = ("arm64-v8a", "armeabi-v7a", "riscv64", "x86_64")
LIMIT = 50_000_000  # Exclusive, in decimal bytes.


def main(argv=None):
    parser = argparse.ArgumentParser(
        description="Check whether four separate APKs total less than 50,000,000 bytes.",
        epilog="ABI labels are supplied by you. Only file metadata is checked, not APK "
               "contents. Exit: 0 under budget, 1 at or above budget, 2 invalid input.",
        allow_abbrev=False,
    )
    for abi in ABIS:
        parser.add_argument("--" + abi, dest=abi, action="append", type=Path,
                            required=True, metavar="APK")
    inputs = vars(parser.parse_args(argv))
    seen = set()
    sizes = {}
    for abi, paths in inputs.items():
        if len(paths) != 1:
            parser.error(f"supply exactly one APK for {abi}")
        path = paths[0]
        try:
            info = stat(path)
        except OSError as error:
            parser.error(f"{abi}: {error}")
        if path.suffix.lower() != ".apk" or not S_ISREG(info.st_mode) or info.st_size <= 0:
            parser.error(f"{abi}: expected a nonempty regular .apk file: {path}")
        identity = (info.st_dev, info.st_ino)
        if identity in seen:
            parser.error(f"{abi}: each ABI needs a separate file: {path}")
        seen.add(identity)
        sizes[abi] = info.st_size

    for abi, size in sizes.items():
        print(f"{abi}: {size} bytes")
    total = sum(sizes.values())
    print(f"Total: {total} bytes")
    if total >= LIMIT:
        print(f"FAIL: minimum reduction (bytes): {total - LIMIT + 1}")
        return 1
    print(f"PASS: additional bytes allowed: {LIMIT - 1 - total}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
