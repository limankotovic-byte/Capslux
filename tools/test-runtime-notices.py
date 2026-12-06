#!/usr/bin/env python3
"""Offline regression tests for inherited Maven licenses."""
import importlib.util
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

spec = importlib.util.spec_from_file_location("collector", Path(__file__).with_name("collect-runtime-notices.py"))
collector = importlib.util.module_from_spec(spec)
spec.loader.exec_module(collector)


class ParentPomTests(unittest.TestCase):
    def test_inherited_license(self):
        with TemporaryDirectory() as directory:
            cache = Path(directory)
            def write_pom(module, body):
                path = cache / "com.example" / module / "1.0" / "hash" / f"{module}-1.0.pom"
                path.parent.mkdir(parents=True)
                path.write_text("<project>" + body + "</project>")
            write_pom("child", "<parent><groupId>com.example</groupId><artifactId>parent</artifactId><version>1.0</version></parent>")
            write_pom("parent", "<licenses><license><name>Apache License 2.0</name><url>https://www.apache.org/licenses/LICENSE-2.0</url></license></licenses>")
            licenses, evidence = collector.resolve_pom_licenses("com.example:child:1.0", cache)
            self.assertEqual("Apache-2.0", collector.classify(*licenses[0]))
            self.assertEqual(["com.example:child:1.0", "com.example:parent:1.0"], [item["coordinate"] for item in evidence])

    def test_parent_cycle_rejected(self):
        with TemporaryDirectory() as directory:
            cache = Path(directory)
            path = cache / "com.example" / "cycle" / "1.0" / "hash" / "cycle-1.0.pom"
            path.parent.mkdir(parents=True)
            path.write_text("<project><parent><groupId>com.example</groupId><artifactId>cycle</artifactId><version>1.0</version></parent></project>")
            with self.assertRaises(ValueError):
                collector.resolve_pom_licenses("com.example:cycle:1.0", cache)


if __name__ == "__main__":
    unittest.main()
