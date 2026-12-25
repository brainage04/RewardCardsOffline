package com.local.rewardcards

import com.google.zxing.BarcodeFormat
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.util.Properties

fun dataFolder(system: String, environment: Map<String, String>, home: Path): Path = when {
    system.startsWith("Windows") -> Path.of(checkNotNull(environment["APPDATA"]) { "APPDATA is not set" }).resolve("RewardCardsOffline")
    system.startsWith("Mac") -> home.resolve("Library/Application Support/RewardCardsOffline")
    else -> (environment["XDG_DATA_HOME"]?.takeIf { it.isNotEmpty() }?.let(Path::of) ?: home.resolve(".local/share")).resolve("rewardcards")
}

/** The cards of a computer, with the keys the Android app uses in its preferences. */
class FileCardStore(private val file: Path) : CardStore {
    private val cards: MutableList<LoyaltyCard> = read()

    override fun savedCards(): List<LoyaltyCard> = cards.toList()

    override fun save(card: LoyaltyCard) {
        val index = cards.indexOfFirst { it.id == card.id }
        if (index < 0) cards += card else cards[index] = card
        write()
    }

    override fun delete(id: String) {
        cards.removeAll { it.id == id }
        write()
    }

    private fun read(): MutableList<LoyaltyCard> {
        if (!Files.exists(file)) return mutableListOf()
        val stored = Properties().apply { Files.newBufferedReader(file).use(::load) }
        fun field(id: String, name: String) = checkNotNull(stored.getProperty("$id.$name")) { "$file has no $id.$name" }
        return stored.getProperty("card_ids").orEmpty().split(",").filter { it.isNotEmpty() }.map { id ->
            LoyaltyCard(id, field(id, "name"), field(id, "color").toInt(), field(id, "value"), BarcodeFormat.valueOf(field(id, "format")), field(id, "code"))
        }.toMutableList()
    }

    private fun write() {
        val stored = Properties()
        stored["card_ids"] = cards.joinToString(",") { it.id }
        for (card in cards) {
            stored["${card.id}.name"] = card.name
            stored["${card.id}.color"] = card.accentColor.toString()
            stored["${card.id}.value"] = card.value
            stored["${card.id}.format"] = card.format.name
            stored["${card.id}.code"] = card.memberCode
        }
        Files.createDirectories(file.parent)
        val ownerOnly = if ("posix" in file.fileSystem.supportedFileAttributeViews()) {
            arrayOf(PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
        } else {
            emptyArray()
        }
        val draft = Files.createTempFile(file.parent, "cards", ".tmp", *ownerOnly)
        Files.newBufferedWriter(draft).use { stored.store(it, null) }
        Files.move(draft, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }
}
