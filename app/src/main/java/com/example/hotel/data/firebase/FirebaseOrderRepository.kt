package com.example.hotel.data.firebase

import com.example.hotel.domain.CartItem
import com.example.hotel.domain.OrderRepository
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

/** Writes orders using the same schema the old CheckOut screen used under "orders/". */
class FirebaseOrderRepository(
    private val db: FirebaseDatabase = FirebaseDatabase.getInstance(),
) : OrderRepository {

    override suspend fun placeOrder(userId: String, items: List<CartItem>, total: Double): Result<String> = try {
        val orderNumber = UUID.randomUUID().toString().substring(0, 8)
        val itemsMap = items.associate {
            UUID.randomUUID().toString() to mapOf(
                "burger_name" to it.burger.name,
                "quantity" to it.quantity,
                "item_cost" to it.lineTotal,
            )
        }
        val order = mapOf(
            "user_id" to userId,
            "order_number" to orderNumber,
            "total_cost" to total,
            "items" to itemsMap,
            "status" to "placed",
            "timestamp" to System.currentTimeMillis(),
        )
        db.getReference("orders").child(UUID.randomUUID().toString()).setValue(order).await()
        Result.success(orderNumber)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
