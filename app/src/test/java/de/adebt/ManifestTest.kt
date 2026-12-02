package de.adebt

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guards permissions the app needs at runtime but the compiler cannot check. */
class ManifestTest {
    private val manifest = listOf("src/main/AndroidManifest.xml", "app/src/main/AndroidManifest.xml")
        .map(::File).first { it.exists() }.readText()

    @Test fun appLockHasBiometricPermission() {
        // Missing USE_BIOMETRIC made BiometricPrompt throw on resume, so the app no longer
        // opened once the app lock was enabled (1.7.0).
        assertTrue(manifest.contains("android.permission.USE_BIOMETRIC"))
    }

    @Test fun noInternetPermission() {
        assertTrue(!manifest.contains("android.permission.INTERNET"))
    }

    @Test fun autoBackupReceiverIsDeclaredAndPrivate() {
        assertTrue(manifest.contains("""<receiver android:name=".AutoBackupReceiver" android:exported="false" />"""))
    }

    @Test fun repeatReceiverAndShareProviderArePrivate() {
        assertTrue(manifest.contains("""<receiver android:name=".RepeatReceiver" android:exported="false" />"""))
        assertTrue(Regex("""FileProvider"\s+android:authorities="\$\{applicationId}\.share"\s+android:exported="false"""").containsMatchIn(manifest))
    }
}
