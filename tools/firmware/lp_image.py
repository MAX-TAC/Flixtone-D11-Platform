#!/usr/bin/env python3
"""Strict offline inspection and control reassembly of a single-device RAW super.

No device access, flashing, AVB changes, partition resizing, or in-place writes.
Layout: AOSP android13-release/fs_mgr/liblp/include/liblp/metadata_format.h
https://github.com/aosp-mirror/platform_system_core/blob/android13-release/fs_mgr/liblp/include/liblp/metadata_format.h
"""
import argparse
import hashlib
import json
import os
import re
import shutil
import struct
from pathlib import Path

SECTOR = 512
BLOCK = 4096
CHUNK = 8 << 20
SIZES = (52, 24, 48, 64)


class ImageError(ValueError):
    pass


def require(condition, message):
    if not condition:
        raise ImageError(message)


def exact(stream, offset, length):
    stream.seek(offset)
    value = stream.read(length)
    require(len(value) == length, f"Short read at {offset}: wanted {length}")
    return value


def digest_file(path):
    with Path(path).open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def checked_name(value):
    raw, _, padding = value.partition(b"\0")
    require(not any(padding), "Nonzero padding in LP name")
    require(re.fullmatch(rb"[A-Za-z0-9_]{1,36}", raw), "Invalid LP name")
    return raw.decode("ascii")


def geometry(value):
    magic, size = struct.unpack_from("<II", value)
    require(magic == 0x616C4467 and size == 52, "Unsupported LP geometry")
    copy = bytearray(value[:size])
    copy[8:40] = bytes(32)
    require(hashlib.sha256(copy).digest() == value[8:40], "Geometry checksum mismatch")
    maximum, slots, block = struct.unpack_from("<III", value, 40)
    require(512 <= maximum <= 4 << 20 and maximum % SECTOR == 0, "Invalid metadata maximum")
    require(1 <= slots <= 32, "Invalid metadata slot count")
    require(block >= SECTOR and block % SECTOR == 0, "Invalid logical block size")
    return {"metadata_max_size": maximum, "metadata_slot_count": slots,
            "logical_block_size": block}


def metadata(value, image_size, geo):
    require(value[:4] == b"0PLA", "Invalid LP metadata magic")
    major, minor, header_size = struct.unpack_from("<HHI", value, 4)
    require(major == 10 and 0 <= minor <= 2, "Unsupported LP version")
    require(header_size == (256 if minor >= 2 else 128), "Unsupported LP header size")
    header = bytearray(value[:header_size])
    header[12:44] = bytes(32)
    require(hashlib.sha256(header).digest() == value[12:44], "Header checksum mismatch")
    table_size = struct.unpack_from("<I", value, 44)[0]
    require(header_size + table_size <= len(value), "Tables exceed metadata region")
    tables = value[header_size:header_size + table_size]
    require(hashlib.sha256(tables).digest() == value[48:80], "Tables checksum mismatch")
    descriptors = [struct.unpack_from("<III", value, 80 + i * 12) for i in range(4)]
    ranges = []
    entries = []
    for (offset, count, size), expected in zip(descriptors, SIZES):
        require(size == expected, "Unsupported LP entry size")
        end = offset + count * size
        require(end <= table_size, "Table descriptor out of bounds")
        if count:
            ranges.append((offset, end))
        entries.append([tables[offset + i * size:offset + (i + 1) * size]
                        for i in range(count)])
    ranges.sort()
    require(all(a[1] <= b[0] for a, b in zip(ranges, ranges[1:])), "Overlapping tables")
    partition_entries, extent_entries, group_entries, device_entries = entries
    require(len(device_entries) == 1, "Only single-device RAW super is supported")
    devices = []
    metadata_end = 3 * BLOCK + 2 * geo["metadata_max_size"] * geo["metadata_slot_count"]
    for entry in device_entries:
        first, align, align_offset, size = struct.unpack_from("<QIIQ", entry)
        require(size == image_size and size % SECTOR == 0, "RAW image/device size mismatch")
        require(first * SECTOR >= metadata_end and first * SECTOR < size,
                "Invalid first logical sector")
        require(not align or align % SECTOR == 0, "Invalid device alignment")
        devices.append({"name": checked_name(entry[24:60]), "size": size,
                        "first_logical_sector": first, "alignment": align,
                        "alignment_offset": align_offset,
                        "flags": struct.unpack_from("<I", entry, 60)[0]})
    groups = [{"name": checked_name(entry[:36]),
               "flags": struct.unpack_from("<I", entry, 36)[0],
               "maximum_size": struct.unpack_from("<Q", entry, 40)[0]}
              for entry in group_entries]
    require(len({g["name"] for g in groups}) == len(groups), "Duplicate LP group")
    extents = []
    for entry in extent_entries:
        count, kind, start, source = struct.unpack("<QIQI", entry)
        require(count > 0 and kind in (0, 1), "Invalid LP extent")
        require(count * SECTOR % geo["logical_block_size"] == 0,
                "Extent size is not a logical block multiple")
        if kind == 0:
            require(source < len(devices), "Extent source out of bounds")
            device = devices[source]
            require(start >= device["first_logical_sector"] and
                    (start + count) * SECTOR <= device["size"], "Extent out of device bounds")
        else:
            require(start == 0 and source == 0, "Invalid ZERO extent")
        extents.append({"num_sectors": count, "target_type": kind,
                        "target_data": start, "target_source": source})
    parts, used, occupied = [], set(), []
    group_bytes = [0] * len(groups)
    for entry in partition_entries:
        name = checked_name(entry[:36])
        attrs, first, count, group_index = struct.unpack_from("<IIII", entry, 36)
        require(attrs & ~15 == 0, "Unsupported partition attributes")
        require(group_index < len(groups) and first + count <= len(extents),
                "Partition table reference out of bounds")
        indexes = set(range(first, first + count))
        require(not used.intersection(indexes), "Extent belongs to multiple partitions")
        used.update(indexes)
        selected = extents[first:first + count]
        size = sum(e["num_sectors"] for e in selected) * SECTOR
        group_bytes[group_index] += size
        for extent in selected:
            if extent["target_type"] == 0:
                start = extent["target_data"]
                occupied.append((start, start + extent["num_sectors"], name))
        parts.append({"name": name, "attributes": attrs, "group": groups[group_index]["name"],
                      "size": size, "extents": selected})
    require(len({p["name"] for p in parts}) == len(parts), "Duplicate partition name")
    require(len(used) == len(extents), "Unreferenced extents")
    occupied.sort()
    require(all(a[1] <= b[0] for a, b in zip(occupied, occupied[1:])), "Overlapping physical extents")
    for index, group in enumerate(groups):
        group["allocated_size"] = group_bytes[index]
        require(not group["maximum_size"] or group_bytes[index] <= group["maximum_size"],
                "Group allocation exceeds maximum")
    return {"version": f"{major}.{minor}", "header_size": header_size,
            "tables_size": table_size,
            "flags": struct.unpack_from("<I", value, 128)[0] if minor >= 2 else 0,
            "metadata_sha256": hashlib.sha256(value[:header_size + table_size]).hexdigest(),
            "devices": devices, "groups": groups, "partitions": parts}


def inspect_image(path, slot=0, expected_sha=None):
    path = Path(path).resolve()
    size = path.stat().st_size
    require(size >= 3 * BLOCK, "Image too small")
    checksum = digest_file(path)
    if expected_sha:
        require(checksum == expected_sha.lower(), "Source image SHA-256 mismatch")
    with path.open("rb") as stream:
        require(exact(stream, 0, 4) != bytes.fromhex("3aff26ed"), "Sparse images are unsupported")
        primary = geometry(exact(stream, BLOCK, BLOCK))
        backup = geometry(exact(stream, 2 * BLOCK, BLOCK))
        require(primary == backup, "Geometry copies differ")
        require(0 <= slot < primary["metadata_slot_count"], "Requested slot out of range")
        copies, parsed = [], {}
        maximum = primary["metadata_max_size"]
        for copy_index, label in enumerate(("primary", "backup")):
            for index in range(primary["metadata_slot_count"]):
                offset = 3 * BLOCK + (copy_index * primary["metadata_slot_count"] + index) * maximum
                raw = exact(stream, offset, maximum)
                item = {"copy": label, "slot": index, "offset": offset}
                if not any(raw):
                    item["status"] = "empty"
                else:
                    try:
                        data = metadata(raw, size, primary)
                        parsed[(label, index)] = data
                        item.update(status="valid", metadata_sha256=data["metadata_sha256"])
                    except (ImageError, struct.error) as error:
                        item.update(status="invalid", error=str(error))
                copies.append(item)
        chosen = parsed.get(("primary", slot))
        other = parsed.get(("backup", slot))
        require(chosen is not None and other is not None, "Selected metadata copies are not valid")
        require(chosen == other, "Selected primary/backup metadata differ")
        for part in chosen["partitions"]:
            if part["size"] >= 2048 and part["extents"][0]["target_type"] == 0:
                require(part["extents"][0]["num_sectors"] * SECTOR >= 2048,
                        "First extent too short for filesystem signature")
                data = exact(stream, part["extents"][0]["target_data"] * SECTOR, 2048)
                part["filesystem_signature"] = "EROFS" if data[1024:1028] == bytes.fromhex("e2e1f5e0") else "unknown"
            else:
                part["filesystem_signature"] = "empty" if not part["size"] else "unknown"
    return {"schema_version": 1, "status": "LP_METADATA_VALIDATED_ONLY", "image": path.name,
            "image_size": size, "image_sha256": checksum, "selected_slot": slot,
            "geometry": primary, "metadata_copies": copies, "metadata": chosen,
            "device_access_performed": False, "flashable_claimed": False}


def write_json(path, value):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("x", encoding="utf-8", newline="\n") as stream:
        json.dump(value, stream, indent=2, ensure_ascii=False)
        stream.write("\n")


def extract_image(path, outdir, slot=0, expected_sha=None):
    result = inspect_image(path, slot, expected_sha)
    source = Path(path).resolve()
    outdir = Path(outdir).resolve()
    require(outdir != source.parent, "Extraction beside the source image is prohibited")
    outdir.mkdir(parents=True, exist_ok=True)
    outputs = [outdir / (p["name"] + ".img") for p in result["metadata"]["partitions"] if p["size"]]
    require(not any(p.exists() or p.is_symlink() for p in outputs), "Extraction output already exists")
    require(not (outdir / "lp-manifest.json").exists(), "Extraction manifest already exists")
    with source.open("rb") as stream:
        for part in result["metadata"]["partitions"]:
            if not part["size"]:
                continue
            output = outdir / (part["name"] + ".img")
            checksum = hashlib.sha256()
            with output.open("xb") as target:
                for extent in part["extents"]:
                    remaining = extent["num_sectors"] * SECTOR
                    stream.seek(extent["target_data"] * SECTOR)
                    while remaining:
                        count = min(CHUNK, remaining)
                        chunk = bytes(count) if extent["target_type"] == 1 else stream.read(count)
                        require(len(chunk) == count, "Short read during extraction")
                        target.write(chunk)
                        checksum.update(chunk)
                        remaining -= count
            require(output.stat().st_size == part["size"], "Extracted size mismatch")
            part.update(extracted_file=output.name, sha256=checksum.hexdigest())
    result["status"] = "LOGICAL_IMAGES_EXTRACTED_NOT_REBUILT"
    write_json(outdir / "lp-manifest.json", result)
    return result


def control_reassemble(path, images_dir, output, expected_sha=None):
    source, output, directory = Path(path).resolve(), Path(output).resolve(), Path(images_dir).resolve()
    require(source != output and not output.exists(), "Reassembly output must be a new file")
    original = inspect_image(source, expected_sha=expected_sha)
    with (directory / "lp-manifest.json").open(encoding="utf-8") as stream:
        extracted = json.load(stream)
    require(extracted["image_sha256"] == original["image_sha256"], "Extraction/source mismatch")
    require(extracted["selected_slot"] == 0, "Control reassembly currently supports slot zero only")
    parts = extracted["metadata"]["partitions"]
    stripped = [{k: v for k, v in p.items() if k not in ("extracted_file", "sha256")} for p in parts]
    require(stripped == original["metadata"]["partitions"], "Extraction mapping mismatch")
    for part in parts:
        if not part["size"]:
            continue
        image = directory / (part["name"] + ".img")
        require(not image.is_symlink() and image.stat().st_size == part["size"], "Invalid logical image")
        require(digest_file(image) == part["sha256"], "Logical image was changed; control mode refuses it")
    output.parent.mkdir(parents=True, exist_ok=True)
    with source.open("rb") as stream, output.open("xb") as target:
        shutil.copyfileobj(stream, target, CHUNK)
    with output.open("r+b") as target:
        for part in parts:
            if not part["size"]:
                continue
            with (directory / (part["name"] + ".img")).open("rb") as stream:
                for extent in part["extents"]:
                    remaining = extent["num_sectors"] * SECTOR
                    if extent["target_type"] == 1:
                        stream.seek(remaining, os.SEEK_CUR)
                        continue
                    target.seek(extent["target_data"] * SECTOR)
                    while remaining:
                        chunk = stream.read(min(CHUNK, remaining))
                        require(bool(chunk), "Short logical image read")
                        target.write(chunk)
                        remaining -= len(chunk)
    checksum = digest_file(output)
    require(checksum == original["image_sha256"], "Control reassembly differs from source")
    return {"status": "LP_CONTROL_REASSEMBLY_BYTE_IDENTICAL", "output": output.name,
            "size": output.stat().st_size, "sha256": checksum, "erofs_rebuilt": False,
            "avb_changed": False, "flashable_claimed": False, "device_access_performed": False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    for name in ("inspect", "extract", "control-reassemble"):
        child = sub.add_parser(name)
        child.add_argument("image", type=Path)
        child.add_argument("--expected-sha256")
        if name != "control-reassemble":
            child.add_argument("--slot", type=int, default=0)
        if name == "inspect":
            child.add_argument("--report", type=Path, required=True)
        elif name == "extract":
            child.add_argument("--outdir", type=Path, required=True)
        else:
            child.add_argument("--images-dir", type=Path, required=True)
            child.add_argument("--output", type=Path, required=True)
            child.add_argument("--report", type=Path, required=True)
    args = parser.parse_args()
    try:
        if args.command == "inspect":
            result = inspect_image(args.image, args.slot, args.expected_sha256)
            write_json(args.report, result)
        elif args.command == "extract":
            result = extract_image(args.image, args.outdir, args.slot, args.expected_sha256)
        else:
            result = control_reassemble(args.image, args.images_dir, args.output, args.expected_sha256)
            write_json(args.report, result)
        print(json.dumps({"status": result["status"], "device_access": False}))
    except (ImageError, OSError, KeyError, json.JSONDecodeError) as error:
        parser.exit(1, f"ERROR: {error}\n")


if __name__ == "__main__":
    main()
