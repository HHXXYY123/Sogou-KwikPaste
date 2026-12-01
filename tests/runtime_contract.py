from pathlib import Path
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / 'app/src/main/java/local/kwikpaste/sogou'


class RuntimeContract(unittest.TestCase):
    def test_apk_carries_in_process_engine(self):
        with zipfile.ZipFile(ROOT / 'app/build/outputs/apk/debug/app-debug.apk') as apk:
            self.assertIn('lib/arm64-v8a/libwetype_jni.so', apk.namelist())

    def test_sogou_data_path_has_no_settings_provider_dependency(self):
        entry = (JAVA / 'ModuleEntry.java').read_text(encoding='utf-8')
        self.assertNotIn('ContentProviderClient', entry)
        self.assertIn('getRemotePreferences', entry)
        self.assertIn('NativeTransport', entry)


if __name__ == '__main__':
    unittest.main()
