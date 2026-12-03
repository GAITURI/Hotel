package interfaces


import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import com.example.hotel.data.CartEntity

@Dao
interface CartDao {
    @Query("SELECT * FROM cart_items ORDER BY name COLLATE NOCASE")
    fun getAllCartItems(): LiveData<List<CartEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCartItem(cartItem: CartEntity)

    @Query("DELETE FROM cart_items WHERE productId = :productId")
    suspend fun removeItem(productId: Int)

    @Query("UPDATE cart_items SET quantity = :newQuantity WHERE productId = :productId")
    suspend fun updateQuantity(productId: Int, newQuantity: Int)

    @Query("DELETE FROM cart_items")
    suspend fun deleteAll()

    @Query("SELECT COALESCE(SUM(quantity), 0) FROM cart_items")
    fun getTotalItems(): LiveData<Int>

    @Query("SELECT COALESCE(SUM(quantity * price), 0.0) FROM cart_items")
    fun getTotalPrice(): LiveData<Double>
}

@Database(entities = [CartEntity::class], version = 1, exportSchema = true)
abstract class CartDatabase : RoomDatabase() {
    abstract fun cartDao(): CartDao
}
