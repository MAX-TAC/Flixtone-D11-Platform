#!/usr/bin/env python3
"""Export legacy EROFS to metadata-preserving PAX tar and compare inventories.

Host Windows permissions/symlinks are never used as Linux filesystem metadata.
Only legacy single-device 4KiB EROFS is supported. Compressed file data is read
by upstream dump.erofs. This does not rebuild AVB or produce a flashable image.
Format references: https://github.com/erofs/erofs-utils/blob/master/include/erofs_fs.h
PAX xattrs: https://github.com/erofs/erofs-utils/blob/master/lib/tar.c
"""
import argparse
import base64
import hashlib
import io
import json
import stat
import struct
import subprocess
import tarfile
import uuid
from pathlib import Path
from urllib.parse import quote

from lp_image import ImageError, exact, require, write_json


class ErofsImage:
    def __init__(self, path, dump, workroot, data_root=None):
        self.path = Path(path).resolve()
        self.stream = self.path.open("rb")
        self.dump = str(Path(dump).resolve())
        self.data_root = Path(data_root).resolve() if data_root else None
        self.native_image = "/work/" + self.path.relative_to(Path(workroot).resolve()).as_posix()
        sb = exact(self.stream, 1024, 128)
        require(struct.unpack_from("<I", sb)[0] == 0xE0F5E1E2, "Not EROFS")
        self.compat = struct.unpack_from("<I", sb, 8)[0]
        self.block = 1 << sb[12]
        self.root = struct.unpack_from("<H", sb, 14)[0]
        self.epoch = struct.unpack_from("<Q", sb, 24)[0]
        self.nsec = struct.unpack_from("<I", sb, 32)[0]
        self.blocks, self.meta, self.shared = struct.unpack_from("<III", sb, 36)
        self.incompat = struct.unpack_from("<I", sb, 80)[0]
        require(self.block == 4096 and not (self.incompat & ~1), "Unsupported EROFS features")
        require(sb[91] == 0, "Long xattr prefixes unsupported")
        require(self.blocks * self.block <= self.path.stat().st_size, "Truncated EROFS")
        self.uuid = str(uuid.UUID(bytes=sb[48:64]))

    def close(self):
        self.stream.close()

    def xattr_entry(self, data, offset):
        length, index, size = struct.unpack_from("<BBH", data, offset)
        end = offset + 4 + length + size
        require(end <= len(data), "Xattr entry exceeds region")
        short = data[offset + 4:offset + 4 + length].decode("utf-8")
        prefixes = {1: "user.", 4: "trusted.", 5: "lustre.", 6: "security."}
        if index in prefixes:
            name = prefixes[index] + short
        else:
            require(index in (2, 3) and not short, "Unsupported xattr namespace")
            name = "system.posix_acl_" + ("access" if index == 2 else "default")
        return name, data[offset + 4 + length:end], (end + 3) & ~3

    def inode(self, nid):
        position = self.meta * self.block + nid * 32
        raw = exact(self.stream, position, 64)
        fmt, icount, mode, small_nlink = struct.unpack_from("<HHHH", raw)
        extended = bool(fmt & 1)
        size = struct.unpack_from("<Q" if extended else "<I", raw, 8)[0]
        address = struct.unpack_from("<I", raw, 16)[0]
        if extended:
            uid, gid = struct.unpack_from("<II", raw, 24)
            mtime, nsec, nlink = struct.unpack_from("<QII", raw, 32)
        else:
            uid, gid = struct.unpack_from("<HH", raw, 24)
            mtime = self.epoch + (struct.unpack_from("<I", raw, 12)[0] if self.compat & 2 else 0)
            nsec = self.nsec
            nlink = 1 if fmt & 16 and not stat.S_ISDIR(mode) else small_nlink
        inode_size = 64 if extended else 32
        xattr_size = 12 + (icount - 1) * 4 if icount else 0
        attrs = {}
        if xattr_size:
            body = exact(self.stream, position + inode_size, xattr_size)
            shared_count = body[4]
            offset = 12 + shared_count * 4
            require(offset <= len(body), "Invalid shared xattr count")
            for index in range(shared_count):
                reference = struct.unpack_from("<I", body, 12 + index * 4)[0]
                shared_pos = self.shared * self.block + reference * 4
                header = exact(self.stream, shared_pos, 4)
                length, _, value_size = struct.unpack("<BBH", header)
                entry = exact(self.stream, shared_pos, 4 + length + value_size)
                name, value, _ = self.xattr_entry(entry, 0)
                require(name not in attrs, "Duplicate xattr")
                attrs[name] = value
            while offset + 4 <= len(body):
                if not any(body[offset:]):
                    break
                name, value, offset = self.xattr_entry(body, offset)
                require(name not in attrs, "Duplicate xattr")
                attrs[name] = value
        return {"nid": nid, "position": position, "inode_size": inode_size,
                "xattr_size": xattr_size, "mode": mode, "uid": uid, "gid": gid,
                "mtime": mtime, "mtime_nsec": nsec, "nlink": nlink, "size": size,
                "layout": (fmt >> 1) & 7, "address": address, "xattrs_raw": attrs}

    def plain_data(self, inode):
        size = inode["size"]
        if not size:
            return b""
        if inode["layout"] == 0:
            return exact(self.stream, inode["address"] * self.block, size)
        require(inode["layout"] == 2, "Expected plain/inline data")
        tail = size % self.block
        full = size - tail
        data = exact(self.stream, inode["address"] * self.block, full) if full else b""
        if tail:
            at = inode["position"] + inode["inode_size"] + inode["xattr_size"]
            require(at // self.block == (at + tail - 1) // self.block, "Inline data crosses block")
            data += exact(self.stream, at, tail)
        return data

    def file_data(self, path, inode):
        if self.data_root is not None and stat.S_ISREG(inode["mode"]):
            target = self.data_root / path
            require(not target.is_symlink() and target.resolve().is_relative_to(self.data_root),
                    "Decoded file escapes content tree")
            data = target.read_bytes()
            require(len(data) == inode["size"], "Decoded content length mismatch: " + path)
            if inode["layout"] in (0, 2):
                require(data == self.plain_data(inode), "Native/plain reader mismatch: " + path)
            return data
        if inode["layout"] in (0, 2):
            return self.plain_data(inode)
        require(inode["layout"] in (1, 3), "Unsupported inode layout")
        result = subprocess.run([self.dump, "--cat", "--path=/" + path, self.native_image],
                                stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False)
        require(result.returncode == 0, f"dump.erofs failed for {path}: exit={result.returncode}, "
                f"stdout_bytes={len(result.stdout)}, stderr=" + result.stderr.decode(errors="replace"))
        require(len(result.stdout) == inode["size"], "Decoded content length mismatch: " + path)
        return result.stdout

    def walk(self):
        visited_directories = set()

        def visit(path, nid):
            inode = self.inode(nid)
            yield path, inode
            if not stat.S_ISDIR(inode["mode"]):
                return
            require(nid not in visited_directories, "Directory cycle/hardlink")
            visited_directories.add(nid)
            raw = self.plain_data(inode)
            for start in range(0, len(raw), self.block):
                block = raw[start:start + self.block]
                require(len(block) >= 12, "Short directory block")
                names_start = struct.unpack_from("<H", block, 8)[0]
                require(names_start % 12 == 0 and 12 <= names_start <= len(block), "Bad dirent region")
                entries = [struct.unpack_from("<QHBB", block, offset)
                           for offset in range(0, names_start, 12)]
                for index, (child, offset, _, _) in enumerate(entries):
                    end = entries[index + 1][1] if index + 1 < len(entries) else len(block)
                    require(names_start <= offset < end <= len(block), "Invalid filename offsets")
                    name = block[offset:end].split(b"\0", 1)[0].decode("utf-8")
                    if name in (".", ".."):
                        continue
                    require(name and "/" not in name and "\\" not in name, "Invalid EROFS filename")
                    child_path = name if path == "." else path + "/" + name
                    yield from visit(child_path, child)
        yield from visit(".", self.root)


def inventory(image, tar_path=None):
    entries, links = [], {}
    output = None
    tar = None
    if tar_path is not None:
        output = Path(tar_path).open("xb")
        tar = tarfile.open(fileobj=output, mode="w", format=tarfile.PAX_FORMAT)
    try:
        for path, inode in image.walk():
            mode = inode["mode"]
            attrs = {key: base64.b64encode(value).decode("ascii")
                     for key, value in sorted(inode["xattrs_raw"].items())}
            record = {"path": path, "mode": mode, "uid": inode["uid"], "gid": inode["gid"],
                      "mtime": inode["mtime"], "mtime_nsec": inode["mtime_nsec"],
                      "nlink": inode["nlink"], "xattrs": attrs}
            info = tarfile.TarInfo(path)
            info.mode = stat.S_IMODE(mode)
            info.uid, info.gid = inode["uid"], inode["gid"]
            info.mtime = inode["mtime"]
            info.pax_headers = {"mtime": f'{inode["mtime"]}.{inode["mtime_nsec"]:09d}'}
            info.pax_headers.update({"LIBARCHIVE.xattr." + quote(key, safe=""): value
                                     for key, value in attrs.items()})
            data = b""
            if stat.S_ISDIR(mode):
                info.type = tarfile.DIRTYPE
            elif stat.S_ISREG(mode):
                data = image.file_data(path, inode)
                record.update(size=len(data), sha256=hashlib.sha256(data).hexdigest())
                previous = links.get(inode["nid"])
                if previous is not None:
                    info.type, info.linkname = tarfile.LNKTYPE, previous
                    record["hardlink_to"] = previous
                    data = b""
                else:
                    links[inode["nid"]] = path
                    info.size = len(data)
            elif stat.S_ISLNK(mode):
                link = image.file_data(path, inode).decode("utf-8")
                info.type, info.linkname = tarfile.SYMTYPE, link
                record["symlink_target"] = link
            else:
                raise ImageError("Unsupported special inode: " + path)
            if tar:
                tar.addfile(info, io.BytesIO(data) if info.isreg() else None)
            entries.append(record)
    finally:
        if tar:
            tar.close()
        if output:
            output.close()
    return {"schema_version": 1, "image": image.path.name, "uuid": image.uuid,
            "build_time": image.epoch, "compat": image.compat, "incompat": image.incompat,
            "entries": sorted(entries, key=lambda item: item["path"])}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("image", type=Path)
    parser.add_argument("--dump", type=Path, required=True)
    parser.add_argument("--workroot", type=Path, required=True)
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--tar", type=Path)
    parser.add_argument("--data-root", type=Path,
                        help="Payload tree independently decoded by fsck.erofs; metadata comes from image")
    parser.add_argument("--compare", type=Path)
    args = parser.parse_args()
    try:
        image = ErofsImage(args.image, args.dump, args.workroot, args.data_root)
        try:
            result = inventory(image, args.tar)
        finally:
            image.close()
        if args.compare:
            original = json.loads(args.compare.read_text(encoding="utf-8"))
            before = {item["path"]: item for item in original["entries"]}
            after = {item["path"]: item for item in result["entries"]}
            differences = []
            for path in sorted(before.keys() | after.keys()):
                if before.get(path) != after.get(path):
                    differences.append({"path": path, "before": before.get(path), "after": after.get(path)})
            result["comparison"] = {"semantic_match": not differences, "differences": differences}
        write_json(args.report, result)
        print(json.dumps({"entries": len(result["entries"]),
                          "semantic_match": result.get("comparison", {}).get("semantic_match"),
                          "flashable_claimed": False}))
        if result.get("comparison", {}).get("differences"):
            raise ImageError("EROFS semantic comparison failed; inspect report")
    except (ImageError, OSError, UnicodeError, struct.error) as error:
        parser.exit(1, f"ERROR: {error}\n")


if __name__ == "__main__":
    main()
