package com.orion.contacts.data.backup

import com.orion.contacts.domain.model.*
import java.time.Instant
import java.util.UUID

/**
 * Minimal vCard 3.0 encoder/decoder (no external dependency).
 * Focuses on fields that matter for interoperability (name, phones, emails, addresses, org, title, note, birthday, url).
 * Orion-specific fields are preserved in the Orion backup format, not in VCF.
 */
object VCardCodec {

    fun encode(contacts: List<Contact>): String = buildString {
        contacts.forEach { c -> append(encodeOne(c)) }
    }

    fun encodeOne(c: Contact): String = buildString {
        appendLine("BEGIN:VCARD")
        appendLine("VERSION:3.0")
        val fn = c.displayName.ifBlank { "Contato" }
        appendLine("FN:${escape(fn)}")
        appendLine("N:${escape(c.lastName)};${escape(c.firstName)};${escape(c.middleName)};${escape(c.prefix)};${escape(c.suffix)}")
        if (c.nickname.isNotBlank()) appendLine("NICKNAME:${escape(c.nickname)}")
        if (c.company.isNotBlank() || c.department.isNotBlank()) {
            val org = listOf(c.company, c.department).filter { it.isNotBlank() }.joinToString(";") { escape(it) }
            appendLine("ORG:$org")
        }
        if (c.jobTitle.isNotBlank()) appendLine("TITLE:${escape(c.jobTitle)}")
        if (c.photoUri.isNullOrBlank().not()) {
            // We don't embed photo bytes in vCard by default to keep files small/private;
            // photos are preserved in Orion backup format.
        }
        c.phones.forEach { p ->
            val type = when (p.label) {
                PhoneLabel.MOBILE -> "CELL"
                PhoneLabel.HOME -> "HOME"
                PhoneLabel.WORK -> "WORK"
                PhoneLabel.MAIN -> "MAIN"
                PhoneLabel.FAX_HOME -> "HOME,FAX"
                PhoneLabel.FAX_WORK -> "WORK,FAX"
                PhoneLabel.PAGER -> "PAGER"
                else -> "VOICE"
            }
            val pref = if (p.isPrimary) ";PREF" else ""
            appendLine("TEL;TYPE=$type$pref:${escape(p.number)}")
        }
        c.emails.forEach { e ->
            val type = when (e.label) {
                EmailLabel.WORK -> "WORK"
                EmailLabel.PERSONAL -> "HOME"
                else -> "INTERNET"
            }
            val pref = if (e.isPrimary) ";PREF" else ""
            appendLine("EMAIL;TYPE=$type$pref:${escape(e.address)}")
        }
        c.addresses.forEach { a ->
            val type = when (a.label) {
                AddressLabel.HOME -> "HOME"
                AddressLabel.WORK -> "WORK"
                else -> "POSTAL"
            }
            // ADR: PO Box;Extended;Street;City;Region;PostalCode;Country
            val street = listOf(a.street, a.number).filter { it.isNotBlank() }.joinToString(", ")
            appendLine("ADR;TYPE=$type:;;${escape(street)};${escape(a.city)};${escape(a.region)};${escape(a.postalCode)};${escape(a.country)}")
        }
        c.websites.forEach { w -> if (w.url.isNotBlank()) appendLine("URL:${escape(w.url)}") }
        c.importantDates.firstOrNull { it.label == DateLabel.BIRTHDAY && it.value.isNotBlank() }?.let {
            appendLine("BDAY:${escape(it.value)}")
        }
        if (c.notes.isNotBlank()) appendLine("NOTE:${escape(c.notes)}")
        c.tags.forEach { t -> if (t.isNotBlank()) appendLine("CATEGORIES:${escape(t)}") }
        appendLine("REV:${Instant.now()}")
        appendLine("UID:orion-${c.id}")
        appendLine("END:VCARD")
    }

    fun decode(input: String): List<Contact> {
        val cards = mutableListOf<Contact>()
        var current: MutableMap<String, MutableList<String>>? = null

        val unfolded = unfoldLines(input)
        for (raw in unfolded) {
            val line = raw.trimEnd('\r', '\n')
            if (line.equals("BEGIN:VCARD", ignoreCase = true)) {
                current = linkedMapOf()
                continue
            }
            if (line.equals("END:VCARD", ignoreCase = true)) {
                current?.let { cards.add(mapToContact(it)) }
                current = null
                continue
            }
            val map = current ?: continue
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val key = line.substring(0, idx).uppercase()
            val value = line.substring(idx + 1)
            map.getOrPut(key) { mutableListOf() }.add(value)
        }
        return cards
    }

    private fun mapToContact(map: Map<String, List<String>>): Contact {
        val fn = unescape(map.entries.firstOrNull { it.key == "FN" || it.key.startsWith("FN;") }?.value?.firstOrNull().orEmpty())
        val n = unescape(map.entries.firstOrNull { it.key == "N" || it.key.startsWith("N;") }?.value?.firstOrNull().orEmpty())
        val parts = n.split(";")
        val last = parts.getOrNull(0).orEmpty()
        val first = parts.getOrNull(1).orEmpty()
        val middle = parts.getOrNull(2).orEmpty()
        val prefix = parts.getOrNull(3).orEmpty()
        val suffix = parts.getOrNull(4).orEmpty()

        val nickname = unescape(map.entries.firstOrNull { it.key.startsWith("NICKNAME") }?.value?.firstOrNull().orEmpty())
        val orgRaw = unescape(map.entries.firstOrNull { it.key.startsWith("ORG") }?.value?.firstOrNull().orEmpty())
        val orgParts = orgRaw.split(";")
        val company = orgParts.getOrNull(0).orEmpty()
        val department = orgParts.getOrNull(1).orEmpty()
        val title = unescape(map.entries.firstOrNull { it.key.startsWith("TITLE") }?.value?.firstOrNull().orEmpty())
        val note = unescape(map.entries.firstOrNull { it.key.startsWith("NOTE") }?.value?.firstOrNull().orEmpty())
        val bday = unescape(map.entries.firstOrNull { it.key.startsWith("BDAY") }?.value?.firstOrNull().orEmpty())

        val phones = map.entries.filter { it.key.startsWith("TEL") }.flatMap { (k, values) ->
            values.map { v ->
                val up = k.uppercase()
                val label = when {
                    "CELL" in up -> PhoneLabel.MOBILE
                    "HOME" in up && "FAX" !in up -> PhoneLabel.HOME
                    "WORK" in up && "FAX" !in up -> PhoneLabel.WORK
                    "MAIN" in up -> PhoneLabel.MAIN
                    "FAX" in up && "HOME" in up -> PhoneLabel.FAX_HOME
                    "FAX" in up && "WORK" in up -> PhoneLabel.FAX_WORK
                    "PAGER" in up -> PhoneLabel.PAGER
                    else -> PhoneLabel.OTHER
                }
                PhoneNumber(label = label, number = unescape(v), isPrimary = "PREF" in up)
            }
        }

        val emails = map.entries.filter { it.key.startsWith("EMAIL") }.flatMap { (k, values) ->
            values.map { v ->
                val up = k.uppercase()
                val label = when {
                    "WORK" in up -> EmailLabel.WORK
                    "HOME" in up -> EmailLabel.PERSONAL
                    else -> EmailLabel.OTHER
                }
                EmailAddress(label = label, address = unescape(v), isPrimary = "PREF" in up)
            }
        }

        val addresses = map.entries.filter { it.key.startsWith("ADR") }.flatMap { (k, values) ->
            values.map { v ->
                val up = k.uppercase()
                val label = when {
                    "HOME" in up -> AddressLabel.HOME
                    "WORK" in up -> AddressLabel.WORK
                    else -> AddressLabel.OTHER
                }
                val a = v.split(";")
                val street = unescape(a.getOrNull(2).orEmpty())
                PostalAddress(
                    label = label,
                    street = street,
                    city = unescape(a.getOrNull(3).orEmpty()),
                    region = unescape(a.getOrNull(4).orEmpty()),
                    postalCode = unescape(a.getOrNull(5).orEmpty()),
                    country = unescape(a.getOrNull(6).orEmpty()),
                )
            }
        }

        val websites = map.entries.filter { it.key.startsWith("URL") }.flatMap { (_, values) ->
            values.map { v -> Website(url = unescape(v)) }
        }

        val categories = map.entries.filter { it.key.startsWith("CATEGORIES") }.flatMap { (_, values) ->
            values.flatMap { unescape(it).split(",") }.map { it.trim() }.filter { it.isNotBlank() }
        }

        val dates = buildList {
            if (bday.isNotBlank()) add(ImportantDate(label = DateLabel.BIRTHDAY, value = bday))
        }

        val finalFirst = first.ifBlank { if (last.isBlank()) fn else "" }
        val finalLast = last

        return Contact(
            id = UUID.randomUUID().toString(),
            firstName = finalFirst,
            middleName = middle,
            lastName = finalLast,
            prefix = prefix,
            suffix = suffix,
            nickname = nickname,
            company = company,
            department = department,
            jobTitle = title,
            notes = note,
            phones = phones,
            emails = emails,
            addresses = addresses,
            websites = websites,
            importantDates = dates,
            tags = categories,
            source = ContactSource.VCF_IMPORT,
        )
    }

    private fun unfoldLines(input: String): List<String> {
        val raw = input.replace("\r\n", "\n").replace('\r', '\n').split("\n")
        val out = mutableListOf<String>()
        for (line in raw) {
            if ((line.startsWith(" ") || line.startsWith("\t")) && out.isNotEmpty()) {
                out[out.lastIndex] = out.last() + line.substring(1)
            } else {
                out.add(line)
            }
        }
        return out
    }

    private fun escape(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\n", "\\n")
        .replace("\r", "")
        .replace(",", "\\,")
        .replace(";", "\\;")

    private fun unescape(value: String): String = buildString {
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                when (val n = value[i + 1]) {
                    'n', 'N' -> append('\n')
                    ',', ';', '\\' -> append(n)
                    else -> append(n)
                }
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }
}
