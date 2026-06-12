package com.example.db

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "user_profiles")
data class UserProfile(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val username: String,
    val password: String,
    val avatarPreset: Int = 1, // 1 to 6
    val customAvatarUri: String? = null
)

@Entity(
    tableName = "user_widgets",
    foreignKeys = [
        ForeignKey(
            entity = UserProfile::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"], unique = true)]
)
data class UserWidgetState(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int,
    val isBetaWidgetAdded: Boolean = false
)

@Dao
interface UserDao {
    @Query("SELECT * FROM user_profiles ORDER BY username ASC")
    fun getAllProfiles(): Flow<List<UserProfile>>

    @Query("SELECT * FROM user_profiles WHERE id = :id")
    suspend fun getProfileById(id: Int): UserProfile?

    @Query("SELECT * FROM user_profiles WHERE username = :username LIMIT 1")
    suspend fun getProfileByUsername(username: String): UserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: UserProfile): Long

    @Update
    suspend fun updateProfile(profile: UserProfile)

    @Delete
    suspend fun deleteProfile(profile: UserProfile)

    @Query("SELECT * FROM user_widgets WHERE userId = :userId LIMIT 1")
    fun getWidgetStateFlow(userId: Int): Flow<UserWidgetState?>

    @Query("SELECT * FROM user_widgets WHERE userId = :userId LIMIT 1")
    suspend fun getWidgetState(userId: Int): UserWidgetState?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWidgetState(widgetState: UserWidgetState)
}

class ProfileRepository(private val userDao: UserDao) {
    val allProfiles: Flow<List<UserProfile>> = userDao.getAllProfiles()

    suspend fun getProfileById(id: Int): UserProfile? = userDao.getProfileById(id)

    suspend fun getProfileByUsername(username: String): UserProfile? = userDao.getProfileByUsername(username)

    suspend fun insertProfile(profile: UserProfile): Long {
        val id = userDao.insertProfile(profile)
        userDao.insertWidgetState(UserWidgetState(userId = id.toInt(), isBetaWidgetAdded = false))
        return id
    }

    suspend fun updateProfile(profile: UserProfile) = userDao.updateProfile(profile)

    suspend fun deleteProfile(profile: UserProfile) = userDao.deleteProfile(profile)

    fun getWidgetStateFlow(userId: Int): Flow<UserWidgetState?> = userDao.getWidgetStateFlow(userId)

    suspend fun getWidgetState(userId: Int): UserWidgetState? = userDao.getWidgetState(userId)

    suspend fun updateWidgetState(widgetState: UserWidgetState) = userDao.insertWidgetState(widgetState)
}

@Database(entities = [UserProfile::class, UserWidgetState::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "retro_boot_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
