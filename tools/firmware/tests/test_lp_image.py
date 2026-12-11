"""Corruption, bounds and original-preservation tests on synthetic RAW images."""
import hashlib
import struct
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lp_image


def fixture(path, start=2048, maximum=0, shared_extent=False):
    size = 2 << 20
    name = lambda value: value.encode().ljust(36, b"\0")
    partitions = (name("system_a") + struct.pack("<IIII", 1, 0, 1, 0) +
                  name("system_b") + struct.pack("<IIII", 1, 0 if shared_extent else 1,
                                                  1 if shared_extent else 0, 0))
    extents = struct.pack("<QIQI", 8, 0, start, 0)
    groups = name("default") + struct.pack("<IQ", 0, maximum)
    devices = struct.pack("<QIIQ", 2048, 1 << 20, 0, size) + name("super") + bytes(4)
    tables = partitions + extents + groups + devices
    header = bytearray(256)
    struct.pack_into("<IHHI", header, 0, 0x414C5030, 10, 2, 256)
    struct.pack_into("<I", header, 44, len(tables))
    header[48:80] = hashlib.sha256(tables).digest()
    offset = 0
    for index, (data, entry_size) in enumerate(zip((partitions, extents, groups, devices), lp_image.SIZES)):
        struct.pack_into("<III", header, 80 + index * 12, offset, len(data) // entry_size, entry_size)
        offset += len(data)
    struct.pack_into("<I", header, 128, 1)
    header[12:44] = hashlib.sha256(header).digest()
    geometry = bytearray(struct.pack("<II32sIII", 0x616C4467, 52, bytes(32), 4096, 1, 4096))
    geometry[8:40] = hashlib.sha256(geometry).digest()
    image = bytearray(size)
    image[4096:4096 + 52] = image[8192:8192 + 52] = geometry
    for at in (12288, 16384):
        image[at:at + 256] = header
        image[at + 256:at + 256 + len(tables)] = tables
    image[(1 << 20):(1 << 20) + 4096] = bytes(range(256)) * 16
    image[(1 << 20) + 1024:(1 << 20) + 1028] = bytes.fromhex("e2e1f5e0")
    path.write_bytes(image)
    return path


class ImageTests(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.root = Path(self.temporary.name)
        self.source = fixture(self.root / "super.img")
        self.original = lp_image.digest_file(self.source)

    def tearDown(self):
        self.temporary.cleanup()

    def test_metadata_and_empty_slot_partition(self):
        data = lp_image.inspect_image(self.source, expected_sha=self.original)
        self.assertEqual(data["metadata"]["version"], "10.2")
        self.assertEqual([x["status"] for x in data["metadata_copies"]], ["valid", "valid"])
        self.assertEqual(data["metadata"]["partitions"][1]["size"], 0)
        self.assertEqual(data["metadata"]["partitions"][0]["filesystem_signature"], "EROFS")

    def test_extract_and_control_reassemble_preserve_original(self):
        extracted = self.root / "extracted"
        lp_image.extract_image(self.source, extracted, expected_sha=self.original)
        result = lp_image.control_reassemble(self.source, extracted, self.root / "control.img", self.original)
        self.assertEqual(result["sha256"], self.original)
        self.assertFalse(result["erofs_rebuilt"])
        self.assertEqual(lp_image.digest_file(self.source), self.original)

    def test_reject_source_hash_mismatch(self):
        with self.assertRaisesRegex(lp_image.ImageError, "SHA-256 mismatch"):
            lp_image.inspect_image(self.source, expected_sha="0" * 64)

    def test_reject_corrupt_geometry_header_and_tables(self):
        for offset in (4096 + 8, 12288 + 12, 12288 + 256):
            with self.subTest(offset=offset):
                path = fixture(self.root / f"bad-{offset}.img")
                with path.open("r+b") as stream:
                    stream.seek(offset)
                    value = stream.read(1)[0]
                    stream.seek(offset)
                    stream.write(bytes([value ^ 1]))
                with self.assertRaises(lp_image.ImageError):
                    lp_image.inspect_image(path)

    def test_reject_extent_out_of_bounds(self):
        path = fixture(self.root / "bounds.img", start=4096)
        with self.assertRaisesRegex(lp_image.ImageError, "Selected metadata"):
            lp_image.inspect_image(path)

    def test_reject_group_overallocation(self):
        path = fixture(self.root / "group.img", maximum=4095)
        with self.assertRaises(lp_image.ImageError):
            lp_image.inspect_image(path)

    def test_reject_shared_partition_extent(self):
        path = fixture(self.root / "shared.img", shared_extent=True)
        with self.assertRaises(lp_image.ImageError):
            lp_image.inspect_image(path)

    def test_reject_overwrite_and_changed_logical_image(self):
        extracted = self.root / "extracted"
        lp_image.extract_image(self.source, extracted)
        with self.assertRaisesRegex(lp_image.ImageError, "already exists"):
            lp_image.extract_image(self.source, extracted)
        with self.assertRaisesRegex(lp_image.ImageError, "new file"):
            lp_image.control_reassemble(self.source, extracted, self.source)
        (extracted / "system_a.img").write_bytes(b"!" * 4096)
        with self.assertRaisesRegex(lp_image.ImageError, "was changed"):
            lp_image.control_reassemble(self.source, extracted, self.root / "refused.img")
        self.assertFalse((self.root / "refused.img").exists())
        self.assertEqual(lp_image.digest_file(self.source), self.original)


if __name__ == "__main__":
    unittest.main()
