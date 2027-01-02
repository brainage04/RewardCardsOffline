package com.local.rewardcards

import com.google.zxing.BarcodeFormat
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFilePermissions
import java.util.Properties

fun dataFolder(system: String, environment: Map<String, String>, home: Path): Path = when {
    system.startsWith("Windows") -> Path.of(checkNotNull(environment["APPDATA"]) { "APPDATA is not set" }).resolve("RewardCardsOffline")
    system.startsWith("Mac") -> home.resolve("Library/Application Support/RewardCardsOffline")
    else -> (environment["XDG_DATA_HOME"]?.takeIf { it.isNotEmpty() }?.let(Path::of) ?: home.resolve(".local/share")).resolve("rewardcards")
}

/** Uses the keys of the Android app's preferences. A change that cannot be written throws and leaves the cards as they were. */
class FileCardStore(private val file: Path) : CardStore {
    @Volatile private var cards = read().cards()

    override fun savedCards(): List<LoyaltyCard> = cards

    override fun save(card: LoyaltyCard) = update {
        val ids = ids()
        if (card.id !in ids) this["card_ids"] = (ids + card.id).joinToString(",")
        this["${card.id}.name"] = card.name
        this["${card.id}.color"] = card.accentColor.toString()
        this["${card.id}.value"] = card.value
        this["${card.id}.format"] = card.format.name
        this["${card.id}.code"] = card.memberCode
    }

    override fun delete(id: String) = update {
        this["card_ids"] = ids().filterNot { it == id }.joinToString(",")
        for (field in listOf("name", "color", "value", "format", "code")) remove("$id.$field")
    }

    private fun read() = Properties().apply {
        if (!Files.notExists(file)) Files.newBufferedReader(file).use(::load)
    }

    private fun Properties.ids() = getProperty("card_ids").orEmpty().split(",").filter(String::isNotEmpty).distinct()

    private fun Properties.cards() = ids().mapNotNull { id ->
        if (!LoyaltyCard.isValidId(id)) return@mapNotNull null
        val name = getProperty("$id.name")?.takeIf { LoyaltyCard.trimmed(it).isNotEmpty() } ?: return@mapNotNull null
        val value = getProperty("$id.value")?.takeIf(String::isNotEmpty) ?: return@mapNotNull null
        val color = getProperty("$id.color")?.toIntOrNull() ?: 0xFF37474F.toInt()
        val storedFormat = getProperty("$id.format")
        val format = BarcodeFormat.entries.firstOrNull { it.name == storedFormat } ?: BarcodeFormat.CODE_128
        val code = getProperty("$id.code")?.takeIf(LoyaltyCard::isValidMemberCode).orEmpty()
        LoyaltyCard(id, name, color, value, format, code)
    }

    private fun update(change: Properties.() -> Unit) {
        Files.createDirectories(file.parent)
        // The data file is replaced on each save, so its inode cannot serve as the lock.
        val lockFile = file.resolveSibling("${file.fileName}.lock")
        FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
            val lock = try {
                channel.tryLock()
            } catch (_: OverlappingFileLockException) {
                null
            } ?: throw IOException("Another window is saving cards. Try again.")
            lock.use {
                // Change only this card; preserve newer edits and unreadable records verbatim.
                val stored = read().apply(change)
                val changed = stored.cards()
                write(stored)
                cards = changed
            }
        }
    }

    private fun write(stored: Properties) {
        val ownerOnly = if ("posix" in file.fileSystem.supportedFileAttributeViews()) {
            arrayOf(PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
        } else {
            emptyArray()
        }
        val draft = Files.createTempFile(file.parent, "cards", ".tmp", *ownerOnly)
        try {
            Files.newBufferedWriter(draft).use { stored.store(it, null) }
            Files.move(draft, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(draft)
        }
    }
}
