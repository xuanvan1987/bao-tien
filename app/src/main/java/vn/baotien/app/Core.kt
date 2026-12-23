package vn.baotien.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.mutableIntStateOf
import java.util.Locale

/** Tín hiệu để giao diện tự cập nhật khi có giao dịch mới. */
object Bus {
    val version = mutableIntStateOf(0)
    val resume = mutableIntStateOf(0)
}

data class AppItem(val name: String, val pkg: String)

data class Tx(val id: Long, val ts: Long, val bank: String, val amount: Long, val type: String, val body: String)

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("baotien", Context.MODE_PRIVATE)
    fun enabled(c: Context): Set<String> =
        sp(c).getStringSet("banks", null)?.toSet() ?: emptySet()
    fun setEnabled(c: Context, s: Set<String>) = sp(c).edit().putStringSet("banks", s.toSet()).apply()
    fun voice(c: Context) = sp(c).getBoolean("voice", true)
    fun setVoice(c: Context, v: Boolean) = sp(c).edit().putBoolean("voice", v).apply()
    fun readAll(c: Context) = sp(c).getBoolean("readAll", false)
    fun setReadAll(c: Context, v: Boolean) = sp(c).edit().putBoolean("readAll", v).apply()
}

class Db(ctx: Context) : SQLiteOpenHelper(ctx.applicationContext, "tx.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE tx(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, bank TEXT, amount INTEGER, type TEXT, body TEXT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}

    fun insert(t: Tx) {
        val v = ContentValues().apply {
            put("ts", t.ts); put("bank", t.bank); put("amount", t.amount)
            put("type", t.type); put("body", t.body)
        }
        writableDatabase.insert("tx", null, v)
    }

    fun list(type: String, limit: Int): List<Tx> {
        val where = if (type == "all") null else "type=?"
        val args = if (type == "all") null else arrayOf(type)
        val out = ArrayList<Tx>()
        readableDatabase.query("tx", null, where, args, null, null, "ts DESC", limit.toString()).use { c ->
            while (c.moveToNext()) {
                out.add(Tx(c.getLong(0), c.getLong(1), c.getString(2), c.getLong(3), c.getString(4), c.getString(5)))
            }
        }
        return out
    }

    fun sum(type: String, from: Long): Long =
        readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(amount),0) FROM tx WHERE type=? AND ts>=?",
            arrayOf(type, from.toString())
        ).use { it.moveToFirst(); it.getLong(0) }
}

data class Parsed(val amount: Long, val type: String)

object Parser {
    private const val CUR = "(?:VND|VNĐ|vnd|đ|Đ|₫)"
    private val signed = Regex("([+\\-−])\\s?(\\d{1,3}(?:[.,]\\d{3})+|\\d{4,9}(?=\\s?$CUR))")
    private val plain = Regex("(\\d{1,3}(?:[.,]\\d{3})+|\\d{4,9})\\s?$CUR")
    private val balance = Regex("(?i)(số dư|so du|sd)[^0-9+\\-]{0,12}[+\\-]?\\d[\\d.,]*(?:\\s?$CUR)?")
    private val inKw = Regex("(?i)nhận|nhan|tăng|tang|ghi có|ghi co|credit|cộng|nạp|hoàn|received|deposit|incoming")
    private val outKw = Regex("(?i)chuyển|chuyen|giảm|giam|ghi nợ|ghi no|debit|thanh toán|thanh toan|rút|trừ|transfer|withdraw|payment|purchase")

    private fun num(s: String) = s.replace(Regex("[.,]"), "").toLong()

    fun parse(raw: String): Parsed? {
        val t = balance.replace(raw, " ")
        signed.find(t)?.let { m ->
            return Parsed(num(m.groupValues[2]), if (m.groupValues[1] == "+") "in" else "out")
        }
        val m = plain.find(t) ?: return null
        val type = when {
            inKw.containsMatchIn(t) -> "in"
            outKw.containsMatchIn(t) -> "out"
            else -> return null
        }
        return Parsed(num(m.groupValues[1]), type)
    }

    fun speech(ctx: Context, bank: String, type: String, amount: Long): String =
        ctx.getString(if (type == "in") R.string.speech_in else R.string.speech_out, bank, amount.toString())
}

class Speaker(ctx: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(ctx.applicationContext) { st ->
            if (st == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
                ready = true
            }
        }
    }

    fun say(text: String) {
        if (ready) tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "baotien")
    }

    fun shutdown() {
        tts?.shutdown()
    }
}
