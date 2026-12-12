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

    def test_wake_and_network_recovery_are_wired(self):
        entry = (JAVA / 'ModuleEntry.java').read_text(encoding='utf-8')
        self.assertIn('registerDefaultNetworkCallback(', entry)
        self.assertIn('Intent.ACTION_USER_UNLOCKED', entry)
        self.assertIn('Intent.ACTION_USER_PRESENT', entry)
        self.assertIn('handler.removeCallbacks(ticker)', entry)
        self.assertIn('transport.request("close"', entry)
        self.assertNotIn('transport.request("reconnect"', entry)

    def test_locked_boot_does_not_touch_credential_storage_on_attach(self):
        entry = (JAVA / 'ModuleEntry.java').read_text(encoding='utf-8')
        before_prepare = entry.split('private void prepare()')[0]
        self.assertNotIn('getNoBackupFilesDir()', before_prepare)
        self.assertNotIn('if (prefs == null) prefs =', entry)

    def test_compatible_sogou_updates_are_not_rejected_by_build_number(self):
        entry = (JAVA / 'ModuleEntry.java').read_text(encoding='utf-8')
        adapter = (JAVA / 'SogouClipboard.java').read_text(encoding='utf-8')
        self.assertNotIn('SogouClipboard.VERSION', entry)
        self.assertNotIn('SogouClipboard.VERSION', (JAVA / 'MainActivity.java').read_text(encoding='utf-8'))
        self.assertIn('verifyContract(', adapter)
        self.assertLess(adapter.index('verifyContract('), adapter.index('module.hook('))

    def test_failed_inbound_writes_have_a_retry_path(self):
        entry = (JAVA / 'ModuleEntry.java').read_text(encoding='utf-8')
        self.assertIn('inbound.received(', entry)
        self.assertIn('inbound.committed(', entry)
        self.assertIn('inbound.acknowledged(', entry)


if __name__ == '__main__':
    unittest.main()
