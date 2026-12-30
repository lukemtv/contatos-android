package com.orion.contacts.data.backup

import android.util.Base64
import com.orion.contacts.domain.model.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Orion backup format (.orionbak)
 *
 * File layout (bytes):
 *   MAGIC(8) = "ORIONBK1"
 *   SALT_LEN(1) + SALT
 *   IV_LEN(1) + IV
 *   ITERATIONS(4, big-endian)
 *   CIPHERTEXT (AES-256-GCM, includes tag)
 *
 * The plaintext is a JSON payload (BackupPayload).
 */
object OrionBackup {
    private val MAGIC = "ORIONBK1".toByteArray(Charsets.UTF_8)
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val KEY_LEN_BITS = 256
    private const val ITERATIONS = 120_000
    private const val GCM_TAG_BITS = 128

    private val json = Json {
        prettyPrint = false
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun export(
        contacts: List<Contact>,
        groups: List<Group>,
        password: CharArray,
        output: OutputStream,
    ) {
        val payload = BackupPayload(
            formatVersion = 1,
            exportedAtEpochMs = System.currentTimeMillis(),
            contacts = contacts.map { it.toBackup() },
            groups = groups.map { it.toBackup() },
        )
        val plaintext = json.encodeToString(payload).toByteArray(Charsets.UTF_8)

        val salt = ByteArray(SALT_LEN).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(password, salt, ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)

        output.write(MAGIC)
        output.write(byteArrayOf(salt.size.toByte()))
        output.write(salt)
        output.write(byteArrayOf(iv.size.toByte()))
        output.write(iv)
        output.write(intToBytes(ITERATIONS))
        output.write(ciphertext)
        output.flush()
    }

    fun import(input: InputStream, password: CharArray): BackupPayload {
        val bytes = input.readBytes()
        var pos = 0
        require(bytes.size > MAGIC.size + 1 + SALT_LEN + 1 + IV_LEN + 4) { "Arquivo de backup inválido" }
        val magic = bytes.copyOfRange(pos, pos + MAGIC.size); pos += MAGIC.size
        require(magic.contentEquals(MAGIC)) { "Formato de backup não reconhecido" }

        val saltLen = bytes[pos].toInt() and 0xFF; pos += 1
        require(saltLen in 8..64) { "Backup corrompido (salt)" }
        val salt = bytes.copyOfRange(pos, pos + saltLen); pos += saltLen

        val ivLen = bytes[pos].toInt() and 0xFF; pos += 1
        require(ivLen in 12..32) { "Backup corrompido (iv)" }
        val iv = bytes.copyOfRange(pos, pos + ivLen); pos += ivLen

        val iterations = bytesToInt(bytes.copyOfRange(pos, pos + 4)); pos += 4
        require(iterations in 10_000..1_000_000) { "Backup corrompido (iterations)" }

        val ciphertext = bytes.copyOfRange(pos, bytes.size)
        val key = deriveKey(password, salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintext = try {
            cipher.doFinal(ciphertext)
        } catch (e: Exception) {
            throw IllegalArgumentException("Senha incorreta ou backup corrompido", e)
        }
        return json.decodeFromString<BackupPayload>(plaintext.toString(Charsets.UTF_8))
    }

    fun exportPlainJson(contacts: List<Contact>, groups: List<Group>): String {
        val payload = BackupPayload(
            formatVersion = 1,
            exportedAtEpochMs = System.currentTimeMillis(),
            contacts = contacts.map { it.toBackup() },
            groups = groups.map { it.toBackup() },
        )
        return Json { prettyPrint = true; encodeDefaults = true; ignoreUnknownKeys = true }.encodeToString(payload)
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password, salt, iterations, KEY_LEN_BITS)
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    private fun intToBytes(v: Int): ByteArray = byteArrayOf(
        ((v ushr 24) and 0xFF).toByte(),
        ((v ushr 16) and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
        (v and 0xFF).toByte(),
    )

    private fun bytesToInt(b: ByteArray): Int =
        ((b[0].toInt() and 0xFF) shl 24) or
            ((b[1].toInt() and 0xFF) shl 16) or
            ((b[2].toInt() and 0xFF) shl 8) or
            (b[3].toInt() and 0xFF)
}

@Serializable
data class BackupPayload(
    val formatVersion: Int,
    val exportedAtEpochMs: Long,
    val contacts: List<ContactBackup>,
    val groups: List<GroupBackup> = emptyList(),
)

@Serializable data class GroupBackup(val id: String, val name: String, val color: Long? = null, val createdAt: Long = 0L, val isSystem: Boolean = false)
@Serializable data class PhoneBackup(val id: String, val label: String, val customLabel: String? = null, val number: String, val normalizedNumber: String = "", val extension: String? = null, val note: String? = null, val isPrimary: Boolean = false)
@Serializable data class EmailBackup(val id: String, val label: String, val customLabel: String? = null, val address: String, val isPrimary: Boolean = false)
@Serializable data class AddressBackup(val id: String, val label: String, val customLabel: String? = null, val street: String = "", val number: String = "", val complement: String = "", val neighborhood: String = "", val city: String = "", val region: String = "", val postalCode: String = "", val country: String = "")
@Serializable data class SocialBackup(val id: String, val label: String, val customLabel: String? = null, val handle: String = "", val url: String? = null)
@Serializable data class WebsiteBackup(val id: String, val label: String, val customLabel: String? = null, val url: String = "")
@Serializable data class ImportantDateBackup(val id: String, val label: String, val customLabel: String? = null, val value: String = "")
@Serializable data class CustomFieldBackup(val id: String, val label: String, val value: String = "")

@Serializable
data class ContactBackup(
    val id: String,
    val firstName: String = "",
    val middleName: String = "",
    val lastName: String = "",
    val prefix: String = "",
    val suffix: String = "",
    val nickname: String = "",
    val preferredName: String = "",
    val phoneticName: String = "",
    val photoBase64: String? = null,
    val company: String = "",
    val jobTitle: String = "",
    val department: String = "",
    val notes: String = "",
    val isFavorite: Boolean = false,
    val isBlocked: Boolean = false,
    val isArchived: Boolean = false,
    val source: String = "LOCAL",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val phones: List<PhoneBackup> = emptyList(),
    val emails: List<EmailBackup> = emptyList(),
    val addresses: List<AddressBackup> = emptyList(),
    val socials: List<SocialBackup> = emptyList(),
    val websites: List<WebsiteBackup> = emptyList(),
    val importantDates: List<ImportantDateBackup> = emptyList(),
    val customFields: List<CustomFieldBackup> = emptyList(),
    val groupIds: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
)

fun Contact.toBackup(photoBytes: ByteArray? = null): ContactBackup = ContactBackup(
    id = id, firstName = firstName, middleName = middleName, lastName = lastName,
    prefix = prefix, suffix = suffix, nickname = nickname, preferredName = preferredName,
    phoneticName = phoneticName,
    photoBase64 = photoBytes?.let { Base64.encodeToString(it, Base64.NO_WRAP) },
    company = company, jobTitle = jobTitle, department = department, notes = notes,
    isFavorite = isFavorite, isBlocked = isBlocked, isArchived = isArchived,
    source = source.name, createdAt = createdAt.toEpochMilli(), updatedAt = updatedAt.toEpochMilli(),
    phones = phones.map { PhoneBackup(it.id, it.label.name, it.customLabel, it.number, it.normalizedNumber, it.extension, it.note, it.isPrimary) },
    emails = emails.map { EmailBackup(it.id, it.label.name, it.customLabel, it.address, it.isPrimary) },
    addresses = addresses.map { AddressBackup(it.id, it.label.name, it.customLabel, it.street, it.number, it.complement, it.neighborhood, it.city, it.region, it.postalCode, it.country) },
    socials = socials.map { SocialBackup(it.id, it.label.name, it.customLabel, it.handle, it.url) },
    websites = websites.map { WebsiteBackup(it.id, it.label.name, it.customLabel, it.url) },
    importantDates = importantDates.map { ImportantDateBackup(it.id, it.label.name, it.customLabel, it.value) },
    customFields = customFields.map { CustomFieldBackup(it.id, it.label, it.value) },
    groupIds = groups.map { it.id },
    tags = tags,
)

fun Group.toBackup() = GroupBackup(id, name, color, createdAt.toEpochMilli(), isSystem)

fun ContactBackup.toDomain(groupsById: Map<String, Group> = emptyMap(), photoUri: String? = null): Contact = Contact(
    id = id, firstName = firstName, middleName = middleName, lastName = lastName,
    prefix = prefix, suffix = suffix, nickname = nickname, preferredName = preferredName,
    phoneticName = phoneticName, photoUri = photoUri,
    company = company, jobTitle = jobTitle, department = department, notes = notes,
    isFavorite = isFavorite, isBlocked = isBlocked, isArchived = isArchived,
    source = runCatching { ContactSource.valueOf(source) }.getOrDefault(ContactSource.BACKUP_IMPORT),
    createdAt = if (createdAt > 0) java.time.Instant.ofEpochMilli(createdAt) else java.time.Instant.now(),
    updatedAt = if (updatedAt > 0) java.time.Instant.ofEpochMilli(updatedAt) else java.time.Instant.now(),
    phones = phones.map { PhoneNumber(it.id, runCatching { PhoneLabel.valueOf(it.label) }.getOrDefault(PhoneLabel.OTHER), it.customLabel, it.number, it.normalizedNumber, it.extension, it.note, it.isPrimary) },
    emails = emails.map { EmailAddress(it.id, runCatching { EmailLabel.valueOf(it.label) }.getOrDefault(EmailLabel.OTHER), it.customLabel, it.address, it.isPrimary) },
    addresses = addresses.map { PostalAddress(it.id, runCatching { AddressLabel.valueOf(it.label) }.getOrDefault(AddressLabel.OTHER), it.customLabel, it.street, it.number, it.complement, it.neighborhood, it.city, it.region, it.postalCode, it.country) },
    socials = socials.map { SocialProfile(it.id, runCatching { SocialLabel.valueOf(it.label) }.getOrDefault(SocialLabel.OTHER), it.customLabel, it.handle, it.url) },
    websites = websites.map { Website(it.id, runCatching { WebsiteLabel.valueOf(it.label) }.getOrDefault(WebsiteLabel.OTHER), it.customLabel, it.url) },
    importantDates = importantDates.map { ImportantDate(it.id, runCatching { DateLabel.valueOf(it.label) }.getOrDefault(DateLabel.OTHER), it.customLabel, it.value) },
    customFields = customFields.map { CustomField(it.id, it.label, it.value) },
    groups = groupIds.mapNotNull { groupsById[it] },
    tags = tags,
)

fun GroupBackup.toDomain() = Group(
    id = id, name = name, color = color,
    createdAt = if (createdAt > 0) java.time.Instant.ofEpochMilli(createdAt) else java.time.Instant.now(),
    isSystem = isSystem,
)

fun decodePhotoBase64(value: String?): ByteArray? {
    if (value.isNullOrBlank()) return null
    return runCatching { Base64.decode(value, Base64.DEFAULT) }.getOrNull()
}
