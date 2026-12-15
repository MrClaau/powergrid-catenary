"""Downloads the mods this one is compiled against into run/mods and libs, and checks that each is the expected file.

Run it from the root of the repository. Files that are already there and correct are kept.
"""
import hashlib
import io
import json
import os
import sys
import urllib.parse
import urllib.request
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def write(folder, name, data, expected):
    if sha256(data) != expected:
        sys.exit(f"{name}: unexpected contents, refusing to use it")
    path = os.path.join(ROOT, folder, name)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as file:
        file.write(data)
    print(f"  {folder}/{name}")


def present(folder, name, expected):
    path = os.path.join(ROOT, folder, name)
    return os.path.exists(path) and sha256(open(path, "rb").read()) == expected


def read_nested(data, path):
    """A path such as a.jar/b.jar reads b.jar inside a.jar."""
    parts = path.split(".jar/")
    for i, part in enumerate(parts):
        data = zipfile.ZipFile(io.BytesIO(data)).read(part if i == len(parts) - 1 else part + ".jar")
    return data


def main():
    mods = json.load(open(os.path.join(ROOT, "tools", "dependencies.json")))["mods"]
    for mod in mods:
        name = urllib.parse.unquote(mod["url"].rsplit("/", 1)[1])
        wanted = [(mod["to"], name, mod["sha256"])] if "to" in mod else []
        wanted += [(inner["to"], inner["path"].rsplit("/", 1)[1], inner["sha256"]) for inner in mod.get("extract", [])]
        if all(present(*entry) for entry in wanted):
            continue
        print(f"{mod['name']}: downloading")
        request = urllib.request.Request(mod["url"], headers={"User-Agent": "powergrid-catenary-build"})
        data = urllib.request.urlopen(request, timeout=120).read()
        if sha256(data) != mod["sha256"]:
            sys.exit(f"{mod['name']}: the download is not the expected file")
        if "to" in mod:
            write(mod["to"], name, data, mod["sha256"])
        for inner in mod.get("extract", []):
            write(inner["to"], inner["path"].rsplit("/", 1)[1], read_nested(data, inner["path"]), inner["sha256"])


if __name__ == "__main__":
    main()
