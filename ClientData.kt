package ir.vakilyar.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "clients")
data class Client(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val nationalId: String = "",
    val phone: String = "",
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface ClientDao {
    @Query("SELECT * FROM clients ORDER BY fullName COLLATE NOCASE")
    fun observeAll(): Flow<List<Client>>

    @Insert
    suspend fun insert(client: Client)

    @Delete
    suspend fun delete(client: Client)

    @Query("SELECT * FROM clients WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): Client?
}

@Database(entities = [Client::class], version = 1, exportSchema = false)
abstract class VakilDatabase : RoomDatabase() {
    abstract fun clientDao(): ClientDao

    companion object {
        @Volatile private var INSTANCE: VakilDatabase? = null

        fun get(context: Context): VakilDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VakilDatabase::class.java,
                    "vakilyar-local.db"
                ).build().also { INSTANCE = it }
            }
    }
}
