package dev.patrickgold.florisboard.dictate.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import dev.patrickgold.florisboard.dictate.update.Checksums
import dev.patrickgold.florisboard.dictate.update.ApkIdentity
import dev.patrickgold.florisboard.dictate.update.SigningIdentity
import java.io.File
import java.security.MessageDigest

internal sealed interface VerifiedApk {
    data object Ok : VerifiedApk
    data class Checksum(val actual: String) : VerifiedApk
    data class Identity(val detail: String) : VerifiedApk
}

internal class UpdateVerifier(private val context: Context) {
    fun verify(file: File, expectedSha256: String): VerifiedApk {
        val actual = sha256(file)
        UpdateLog.line("verify", "actual sha256 $actual")
        if (!Checksums.matches(actual, expectedSha256)) return VerifiedApk.Checksum(actual)
        val candidate = identity(file) ?: return VerifiedApk.Identity("could not read the apk signer")
        val installed = installedIdentity() ?: return VerifiedApk.Identity("could not read the installed signer")
        UpdateLog.line("verify", "installed certs ${installed.certificateSha256.joinToString()}")
        UpdateLog.line("verify", "apk certs ${candidate.certificateSha256.joinToString()}")
        if (candidate.certificateHistory.isNotEmpty()) {
            UpdateLog.line("verify", "apk lineage ${candidate.certificateHistory.joinToString(" -> ")}")
        }
        if (candidate.packageName != context.packageName) {
            return VerifiedApk.Identity("package ${candidate.packageName}")
        }
        if (!ApkIdentity.acceptsUpdate(installed, candidate)) {
            return VerifiedApk.Identity("installed certificate is not in the apk lineage")
        }
        return VerifiedApk.Ok
    }

    private fun installedIdentity(): SigningIdentity? {
        val info = if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        }
        return identityOf(info)
    }

    private fun identity(file: File): SigningIdentity? {
        val info = (
            if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            }
            ) ?: return null
        info.applicationInfo?.apply {
            sourceDir = file.absolutePath
            publicSourceDir = file.absolutePath
        }
        return identityOf(info)
    }

    private fun identityOf(info: PackageInfo): SigningIdentity? = try {
        val signing = info.signingInfo ?: return null
        val signers = signing.apkContentsSigners?.toList().orEmpty()
        if (signers.isEmpty() || info.packageName.isNullOrBlank()) return null
        val history = signing.signingCertificateHistory?.map { digest(it) }.orEmpty()
        SigningIdentity(info.packageName, signers.map { digest(it) }.toSet(), history)
    } catch (_: Throwable) {
        null
    }

    private fun digest(signature: android.content.pm.Signature): String =
        MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

internal class UpdateInstaller(private val context: Context) {
    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun unknownSourcesIntent(): Intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun commit(file: File): Int {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
            if (Build.VERSION.SDK_INT >= 31) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        UpdateLog.line("install", "session $sessionId size ${file.length()}")
        installer.openSession(sessionId).use { session ->
            session.openWrite("dictatevoice", 0, file.length()).use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
                session.fsync(out)
            }
            val callback = Intent(context, UpdateInstallReceiver::class.java)
                .setPackage(context.packageName)
                .putExtra(UpdateInstallReceiver.EXTRA_SESSION, sessionId)
            val pending = android.app.PendingIntent.getBroadcast(
                context,
                sessionId,
                callback,
                android.app.PendingIntent.FLAG_MUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
            )
            session.commit(pending.intentSender)
        }
        return sessionId
    }
}
