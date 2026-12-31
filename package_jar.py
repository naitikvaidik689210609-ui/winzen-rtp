#!/usr/bin/env python3
"""Builds the JAR without Maven. Usage: python3 package_jar.py /path/to/paper-server
The server must have run once (for libraries/). Requires JDK 25."""
import os
import pathlib
import subprocess
import sys
import tempfile
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent
OUT = ROOT / "target" / "WinZenRTP-1.2.0.jar"


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    server = pathlib.Path(sys.argv[1]).resolve()
    libs = [str(p) for folder in ("libraries", "versions") for p in (server / folder).rglob("*.jar")]
    if not libs:
        sys.exit("No jars in libraries/. Start the Paper server once first.")
    sources = [str(p) for p in (ROOT / "src/main/java").rglob("*.java")]
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "--release", "25", "-encoding", "UTF-8",
                        "-cp", os.pathsep.join(libs), "-d", tmp, *sources], check=True)
        OUT.parent.mkdir(exist_ok=True)
        with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as jar:
            jar.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\n\r\n")
            for base in (pathlib.Path(tmp), ROOT / "src/main/resources"):
                for path in base.rglob("*"):
                    if path.is_file():
                        jar.write(path, path.relative_to(base).as_posix())
    print("OK:", OUT)


if __name__ == "__main__":
    main()
