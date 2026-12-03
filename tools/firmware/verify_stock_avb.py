#!/usr/bin/env python3
"""Read-only baseline signature/hashtree checks using a pinned avbtool module.

No signing, FEC regeneration, trust-anchor change, device access or flashing.
An embedded-key signature check does not prove OEM trust or boot acceptance.
"""
import argparse
import hashlib
import importlib.util
import json
import os
from pathlib import Path

from lp_image import digest_file, require, write_json


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--avbtool", type=Path, required=True)
    parser.add_argument("--source-dir", type=Path, required=True)
    parser.add_argument("--logical-dir", type=Path, required=True)
    parser.add_argument("--openssl-dir", type=Path)
    parser.add_argument("--report", type=Path, required=True)
    args = parser.parse_args()
    repo = Path(__file__).resolve().parents[2]
    baseline = json.loads((repo / "firmware/v1/baseline-manifest.json").read_text(encoding="utf-8"))
    pin = json.loads((repo / "firmware/v1/avb-toolchain.json").read_text(encoding="utf-8"))
    require(digest_file(args.avbtool) == pin["sha256"], "Unreviewed AVB tool source")
    if args.openssl_dir:
        os.environ["PATH"] = str(args.openssl_dir.resolve()) + os.pathsep + os.environ.get("PATH", "")
    spec = importlib.util.spec_from_file_location("pinned_avbtool", args.avbtool)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    engine = module.Avb()
    snapshots = {}
    parsed = {}
    signatures = []
    for name in ("vbmeta_a.img", "vbmeta_system_a.img"):
        path = args.source_dir / name
        expected = next(item["sha256"] for item in baseline["images"] if item["file"].endswith("/" + name))
        snapshots[name] = digest_file(path)
        require(snapshots[name] == expected, "Baseline metadata image mismatch: " + name)
        image = module.ImageHandler(str(path), read_only=True)
        _, header, descriptors, _ = engine._parse_image(image)
        blob = path.read_bytes()
        algorithm, _ = module.lookup_algorithm_by_type(header.algorithm_type)
        require(algorithm == "SHA256_RSA4096", "Unexpected baseline AVB algorithm")
        require(module.verify_vbmeta_signature(header, blob), "VBMeta signature mismatch: " + name)
        at = 256 + header.authentication_data_block_size + header.public_key_offset
        key = blob[at:at + header.public_key_size]
        parsed[name] = (image, descriptors, key)
        signatures.append({"file": name, "algorithm": algorithm, "flags": header.flags,
                           "rollback_index": header.rollback_index,
                           "embedded_public_key_sha1": hashlib.sha1(key).hexdigest(),
                           "signature_valid_with_embedded_key": True})
    root_descriptors = parsed["vbmeta_a.img"][1]
    chain = [item for item in root_descriptors
             if isinstance(item, module.AvbChainPartitionDescriptor) and item.partition_name == "vbmeta_system"]
    require(len(chain) == 1, "Expected one vbmeta_system chain descriptor")
    require(chain[0].public_key == parsed["vbmeta_system_a.img"][2], "Chain public key mismatch")
    trees = []
    for owner, (image, descriptors, _) in parsed.items():
        for item in descriptors:
            if not isinstance(item, module.AvbHashtreeDescriptor):
                continue
            require(item.partition_name in ("system", "vendor", "product", "system_ext"), "Unexpected hashtree target")
            require(item.verify(str(args.logical_dir), "_a.img", {}, image, False),
                    "Original hashtree mismatch: " + item.partition_name)
            trees.append({"partition": item.partition_name, "descriptor_owner": owner,
                          "hash_algorithm": item.hash_algorithm,
                          "image_size": item.image_size, "tree_offset": item.tree_offset,
                          "tree_size": item.tree_size, "data_block_size": item.data_block_size,
                          "hash_block_size": item.hash_block_size,
                          "root_digest_and_stored_tree_match": True,
                          "fec_num_roots": getattr(item, "fec_num_roots", None),
                          "fec_verified": False})
    require({item["partition"] for item in trees} == {"system", "vendor", "product", "system_ext"},
            "Incomplete original hashtree coverage")
    for name, checksum in snapshots.items():
        require(digest_file(args.source_dir / name) == checksum, "Source metadata image changed")
    result = {"schema_version": 1, "verified_date": "2026-12-03",
              "status": "ORIGINAL_AVB_CHECKS_PASSED_READ_ONLY",
              "tool_source_commit": pin["source_commit"], "tool_sha256": pin["sha256"],
              "metadata_images": signatures, "system_chain_key_matches": True,
              "system_chain_rollback_location": chain[0].rollback_index_location,
              "hashtrees": sorted(trees, key=lambda item: item["partition"]),
              "other_chains_not_verified": sorted(item.partition_name for item in root_descriptors
                  if isinstance(item, module.AvbChainPartitionDescriptor) and item.partition_name != "vbmeta_system"),
              "oem_trust_anchor_independently_verified": False, "fec_verified": False,
              "new_image_signed": False, "original_images_modified": False,
              "device_access_performed": False, "flashable_claimed": False}
    write_json(args.report, result)
    print(json.dumps({"status": result["status"], "hashtrees": len(trees)}))


if __name__ == "__main__":
    main()
