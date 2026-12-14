package com.noshare.keyboard

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteOpenHelper
import android.database.sqlite.SQLiteDatabase
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import java.util.concurrent.Executors

private class WordsDb(context: Context) : SQLiteOpenHelper(context, "lexicon.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE frequency(id INTEGER PRIMARY KEY, hits INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE custom(id INTEGER PRIMARY KEY AUTOINCREMENT, word TEXT NOT NULL, py TEXT NOT NULL, UNIQUE(word,py))")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
}

/** One shared in-memory snapshot on the main thread. A serial worker owns all
 * disk operations so cleared counters cannot be restored by older writes. */
class LocalLexicon private constructor(private val app: android.app.Application) {
    companion object {
        private var instance: LocalLexicon? = null
        fun get(context: Context) = instance ?: LocalLexicon(context.applicationContext as android.app.Application).also { instance = it }
    }
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val database = WordsDb(app)
    private val db get() = database.writableDatabase
    private val settings = app.getSharedPreferences("keyboard", Context.MODE_PRIVATE)
    private var index: Dictionary? = null
    lateinit var next: CodeIndex
        private set
    lateinit var english: EnglishWords
        private set
    private val codes = mutableMapOf<Mode, CodeIndex>()
    private var generation = 0
    fun layout(mode: Mode, done: (CodeIndex?) -> Unit) {
        val stamp = ++generation
        if (mode == Mode.PINYIN || mode in codes) return done(codes[mode])
        worker.execute {
            val index = CodeIndex(app.assets.open("${mode.asset}.idx"))
            main.post {
                codes[mode] = index
                if (stamp == generation) done(index)
            }
        }
    }

    private val callbacks = mutableListOf<(Dictionary) -> Unit>()
    private val profile get() = checkNotNull(index).personal
    private val readings by lazy { Readings(app.assets.open("readings.txt").reader()) }

    private fun failed() {
        main.post { Toast.makeText(app, "本地词库读写失败，请检查设备存储空间", Toast.LENGTH_LONG).show() }
    }

    init {
        worker.execute {
            val dict = Dictionary(app.assets.open("lexicon.bin"))
            next = CodeIndex(app.assets.open("next.idx"))
            english = EnglishWords(app.assets.open("english.bin"))
            val personal = dict.personal
            personal.enabled = settings.getBoolean("learn", false)
            try {
                db.rawQuery("SELECT id,hits FROM frequency", null).use { c ->
                    while (c.moveToNext()) personal.counts[c.getLong(0)] = c.getInt(1)
                }
                db.rawQuery("SELECT id,word,py FROM custom ORDER BY id", null).use { c ->
                    while (c.moveToNext()) {
                        val word = CustomWord(-c.getLong(0), c.getString(1), c.getString(2).split(' '))
                        personal.insert(word)
                    }
                }
            } catch (_: android.database.SQLException) { failed() }
            personal.persistCount = { id, hits ->
                worker.execute {
                    try {
                        db.execSQL("INSERT OR REPLACE INTO frequency(id,hits) VALUES(?,?)", arrayOf<Any>(id, hits))
                    } catch (_: android.database.SQLException) { failed() }
                }
            }
            main.post {
                index = dict
                callbacks.forEach { it(dict) }
                callbacks.clear()
            }
        }
    }

    fun ready(callback: (Dictionary) -> Unit) {
        val dict = index
        if (dict == null) callbacks.add(callback) else callback(dict)
    }

    fun enable(value: Boolean) {
        profile.enabled = value
        settings.edit().putBoolean("learn", value).apply()
    }

    fun pronounce(text: String, done: (String) -> Unit) {
        worker.execute {
            val value = readings.describe(text)
            main.post { done(value) }
        }
    }

    fun resolve(text: String, py: String, result: (List<String>?) -> Unit) {
        worker.execute {
            val parts = readings.resolve(text, py)
            main.post { result(parts) }
        }
    }

    private fun write(work: () -> Unit) {
        worker.execute {
            try { work() } catch (_: android.database.SQLException) { failed() }
        }
    }

    fun add(text: String, py: List<String>, done: () -> Unit) {
        write {
            val row = ContentValues().apply {
                put("word", text)
                put("py", py.joinToString(" "))
            }
            val id = -db.insertWithOnConflict("custom", null, row, SQLiteDatabase.CONFLICT_IGNORE)
            main.post {
                if (id < 0) profile.insert(CustomWord(id, text, py))
                done()
            }
        }
    }

    fun importWords(values:List<Pair<String,String>>,done:(Int)->Unit) {
        val known = profile.words.values.map { it.text.lowercase() to it.syllables }.toSet()
        worker.execute {
            val valid=values.map { (text,code) ->
                val parts=readings.resolve(text,code)
                if(parts==null) { main.post { done(-1) }; return@execute }
                text to parts
            }.distinctBy { it.first.lowercase() to it.second }.filterNot { it.first.lowercase() to it.second in known }
            if (valid.size+known.size>500) { main.post { done(-1) };return@execute }
            val result=mutableListOf<CustomWord>()
            try {
                val sql=db
                sql.beginTransaction()
                try {
                    for ((w,py) in valid) {
                        val row=ContentValues().apply { put("word",w);put("py",py.joinToString(" ")) }
                        val id=sql.insertWithOnConflict("custom",null,row,SQLiteDatabase.CONFLICT_IGNORE)
                        if(id>0) result.add(CustomWord(-id,w,py))
                    }
                    sql.setTransactionSuccessful()
                } finally { sql.endTransaction() }
                main.post { result.forEach(profile::insert);done(result.size) }
            } catch (_: android.database.SQLException) { main.post { done(-1) } }
        }
    }

    fun clearCounts(done: () -> Unit) {
        profile.counts.clear()
        write {
            db.delete("frequency", null, null)
            main.post { done() }
        }
    }

    fun remove(id: Long?, done: () -> Unit) {
        require(id == null || id < 0)
        profile.remove(id)
        write {
            val sql = db
            sql.beginTransaction()
            try {
                if (id == null) {
                    sql.delete("custom", null, null)
                    sql.delete("frequency", "id < 0", null)
                } else {
                    sql.delete("custom", "id=?", arrayOf((-id).toString()))
                    sql.delete("frequency", "id=?", arrayOf(id.toString()))
                }
                sql.setTransactionSuccessful()
            } finally { sql.endTransaction() }
            main.post { done() }
        }
    }
}
