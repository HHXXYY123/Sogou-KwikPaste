"""Verify a signed, minified Release APK without a device.
Run after assembleRelease: python tests/release_contract.py
"""
from pathlib import Path
import os
import subprocess
import re
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]
APK = ROOT / 'app/build/outputs/apk/release/app-release.apk'


class ReleaseContract(unittest.TestCase):
    def test_release_configuration_is_explicit(self):
        gradle = (ROOT / 'app/build.gradle.kts').read_text(encoding='utf-8')
        self.assertIn('isMinifyEnabled = true', gradle)
        self.assertIn('isShrinkResources = true', gradle)
        self.assertIn('isDebuggable = false', gradle)
        rules = (ROOT / 'app/proguard-rules.pro').read_text(encoding='utf-8')
        self.assertIn('local.kwikpaste.sogou.ModuleEntry', rules)
        self.assertIn('local.kwikpaste.sogou.NativeTransport', rules)
        self.assertIn('native <methods>', rules)

    def test_release_is_signed_and_preserves_runtime_entrypoints(self):
        self.assertTrue(APK.is_file(), 'assembleRelease has not produced a signed APK')
        with zipfile.ZipFile(APK) as apk:
            self.assertIsNone(apk.testzip())
            names = apk.namelist()
            self.assertIn('lib/arm64-v8a/libwetype_jni.so', names)
            native = apk.read('lib/arm64-v8a/libwetype_jni.so')
            self.assertIn(b'Java_local_kwikpaste_sogou_NativeTransport_dispatch\0', native)
            self.assertEqual(apk.read('META-INF/xposed/java_init.list').decode().strip(),
                             'local.kwikpaste.sogou.ModuleEntry')
            dex = b''.join(apk.read(n) for n in names if n.startswith('classes') and n.endswith('.dex'))
            for marker in [b'Llocal/kwikpaste/sogou/ModuleEntry;',
                           b'Llocal/kwikpaste/sogou/NativeTransport;',
                           b'Sogou candidate hooks ready',
                           b'com.sogou.clipboard.repository.utils.i']:
                self.assertIn(marker, dex)
            for name in ['assets/legal/LICENSE', 'assets/legal/THIRD_PARTY_NOTICES.md']:
                self.assertIn(name, names)
            self.assertIn(b'MITNC-1.0', apk.read('assets/legal/LICENSE'))
            legal_files = [ROOT / 'LICENSE', ROOT / 'THIRD_PARTY_NOTICES.md']
            legal_files.extend(p for p in (ROOT / 'licenses').rglob('*') if p.is_file())
            for path in legal_files:
                self.assertEqual(apk.read('assets/legal/' + path.relative_to(ROOT).as_posix()),
                                 path.read_bytes())
            native_debug = ROOT / 'artifacts/Sogou-KwikPaste-v0.2.4-arm64-debug.apk'
            if native_debug.is_file():
                self.assertLess(APK.stat().st_size, native_debug.stat().st_size)

    def test_certificate_matches_existing_install_and_debuggable_is_false(self):
        sdk_value = os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT')
        self.assertTrue(sdk_value, 'set ANDROID_HOME to the Android SDK')
        sdk = Path(sdk_value)
        self.assertTrue(sdk.is_dir(), 'set ANDROID_HOME to the Android SDK')
        suffix = '.bat' if os.name == 'nt' else ''
        signer = sdk / 'build-tools' / '37.0.0' / ('apksigner' + suffix)
        analyzer = sdk / 'cmdline-tools' / 'latest' / 'bin' / ('apkanalyzer' + suffix)
        signed = subprocess.run([str(signer), 'verify', '--print-certs', str(APK)],
                                capture_output=True, text=True, errors='replace', check=True)
        certificate = re.search(r'certificate SHA-256 digest: ([0-9a-f]{64})', signed.stdout)
        self.assertIsNotNone(certificate, signed.stdout)
        # Public certificate fingerprint, not a signing credential.
        self.assertEqual(certificate.group(1),
                         '0e6f9c25c0685776b6f01816fe99e0b491ef85e95675024adf0e1b214c9279d6')
        result = subprocess.run([str(analyzer), 'manifest', 'debuggable', str(APK)],
                                capture_output=True, text=True, errors='replace', check=True)
        self.assertEqual(result.stdout.strip(), 'false')


if __name__ == '__main__':
    unittest.main(verbosity=2)
