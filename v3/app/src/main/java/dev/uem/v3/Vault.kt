package dev.uem.v3

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class Slot(val id: Long, val club: String, val year: Int, val week: Int)
data class Session(val id: Long, val revision: Int, val world: Universe, val state: Career, val last: List<Score?>)

/** One connection and one writer. Never replace a save from a stale screen or publish an uncommitted week. */
class Vault(context: Context) : SQLiteOpenHelper(context, "uem_v3.sqlite", null, 1) {
    private val geo by lazy { Geography { context.assets.open(it).bufferedReader().use { it.readText() } } }
    fun geography() = geo
    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE careers(id INTEGER PRIMARY KEY, club TEXT NOT NULL,
            year INTEGER NOT NULL, week INTEGER NOT NULL, rev INTEGER NOT NULL, payload TEXT NOT NULL)""")
        db.execSQL("""CREATE TABLE games(career INTEGER NOT NULL REFERENCES careers(id),
            year INTEGER NOT NULL, week INTEGER NOT NULL, sport INTEGER NOT NULL, home INTEGER NOT NULL,
            away INTEGER NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(career,year,week,sport,home))""")
        db.execSQL("CREATE INDEX away_games ON games(career,sport,away,year,week)")
        db.execSQL("CREATE INDEX home_games ON games(career,sport,home,year,week)")
    }
    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        error("Unsupported migration from $old to $new")
    }
    fun slots() = readableDatabase.rawQuery("SELECT id,club,year,week FROM careers ORDER BY id DESC", null).use { rows ->
        buildList { while (rows.moveToNext()) add(Slot(rows.getLong(0), rows.getString(1), rows.getInt(2), rows.getInt(3))) }
    }
    private fun values(state: Career, rev: Int) = ContentValues().apply {
        put("year", state.year); put("week", state.week); put("rev", rev)
        put("payload", Json.encodeToString(state))
    }
    fun create(w: Universe, mine: Int): Session {
        val c = Career(w.seed, w.start, mine)
        val id = writableDatabase.insertOrThrow("careers", null, values(c, 0).apply { put("club", w.club(mine).name) })
        return Session(id, 0, w, c, listOf(null, null))
    }
    fun open(id: Long): Session {
        val (rev, c) = readableDatabase.rawQuery("SELECT rev,payload FROM careers WHERE id=?", arrayOf("$id")).use {
            check(it.moveToFirst()) { "Career unavailable" }
            it.getInt(0) to Json.decodeFromString<Career>(it.getString(1))
        }
        val w = Universe(geo, c.seed, c.start)
        val last = Sport.entries.map { sport ->
            readableDatabase.rawQuery("""SELECT payload FROM games WHERE career=? AND sport=? AND
                (home=? OR away=?) ORDER BY year DESC, week DESC LIMIT 1""",
                arrayOf("$id", "${sport.ordinal}", "${c.mine}", "${c.mine}")).use {
                if (it.moveToFirst()) Json.decodeFromString<Score>(it.getString(0)) else null
            }
        }
        return Session(id, rev, w, c, last)
    }
    fun history(id: Long, game: Sport, year: Int, club: Int): List<Score> =
        readableDatabase.rawQuery("""SELECT payload FROM games WHERE career=? AND year=? AND sport=?
            AND (home=? OR away=?) ORDER BY week DESC""", arrayOf("$id","$year","${game.ordinal}","$club","$club")).use { r ->
            buildList { while (r.moveToNext()) add(Json.decodeFromString<Score>(r.getString(0))) }
        }

    fun edit(s: Session, sport: Sport, orders: Orders) = commit(s, Turn(s.state.withOrders(sport, orders), emptyList()))
    fun continueCareer(s: Session, progress: ((Int,Int)->Unit)? = null): Session = commit(s, if (s.state.week == 14) Turn(s.state.nextYear(), emptyList())
        else Calendar.advance(s.world, s.state, progress))

    private fun commit(s: Session, turn: Turn): Session {
        val db = writableDatabase
        val last = s.last.toMutableList()
        db.beginTransaction()
        try {
            check(db.update("careers", values(turn.after, s.revision + 1), "id=? AND rev=?",
                arrayOf("${s.id}", "${s.revision}")) == 1) { "Career changed. Reopen the latest revision." }
            db.compileStatement("INSERT INTO games VALUES(?,?,?,?,?,?,?)").use { insert ->
                for (score in turn.results) {
                    val f = score.fixture
                    insert.bindLong(1, s.id)
                    insert.bindLong(2, f.year.toLong())
                    insert.bindLong(3, f.week.toLong())
                    insert.bindLong(4, f.game.ordinal.toLong())
                    insert.bindLong(5, f.home.toLong())
                    insert.bindLong(6, f.away.toLong())
                    insert.bindString(7, Json.encodeToString(score))
                    insert.executeInsert()
                    if (f.contains(s.state.mine)) last[f.game.ordinal] = score
                }
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return s.copy(state = turn.after, revision = s.revision + 1, last = last)
    }
}
