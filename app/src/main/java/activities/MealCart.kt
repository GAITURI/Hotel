package activities


import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.hotel.R
import com.example.hotel.data.PizzaDessertAdapter
import com.google.android.material.bottomnavigation.BottomNavigationView
import data.Burgers
import data.CartItem
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import utils.RetrofitInstance
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.hotel.data.local.toDomain
import com.example.hotel.utils.HotelContainer
import kotlinx.coroutines.launch
import java.io.IOException

class MealCart :AppCompatActivity() {
    //private lateinit var declares private, non-nullable properties that can be initalized later
    private lateinit var recyclerView: RecyclerView
    private lateinit var manager: RecyclerView.LayoutManager
    private lateinit var adapter: PizzaDessertAdapter
    private lateinit var proceedToCart: Button
    private val cartItems=ArrayList<CartItem>()
    private val cartRequestCode=123
    private lateinit var bottomNavigationView:BottomNavigationView
    private lateinit var fragmentContainer: View
//this function handles starting the activity
    //we update it based on the changes made in checkout


    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mealcart)

        bottomNavigationView= findViewById(R.id.bottom_navigation)
        recyclerView=findViewById(R.id.pizzaDessertRecyclerView)

        manager= LinearLayoutManager(this)
        recyclerView.layoutManager= manager
        // 1. Initialize the adapter FIRST
        //this refers to the instance of pizzadessertadapter created in mealcart activity
        adapter= PizzaDessertAdapter(burgers= mutableListOf()){
                cartItem ->
            val existingItemIndex= cartItems.indexOfFirst{it.burger.id == cartItem.burger.id }
            if(existingItemIndex != -1){
                cartItems[existingItemIndex].quantity +=1

            }else{
                val newCartItem = CartItem(cartItem.burger, 1)
                cartItems.add(newCartItem)

            }
        }
        recyclerView.adapter= adapter
        // 2. Observe the local Room database
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {

                HotelContainer.getRepository(applicationContext).observeBurgers()
                    .collect { cachedBurgers ->

                        adapter.burgers = cachedBurgers
                            .map { it.toDomain() }
                            .toMutableList()

                        adapter.notifyDataSetChanged()
                    }
            }
        }
        // 3. Request a refresh only when the repository determines it is necessary
        lifecycleScope.launch {
            try {
                val result =
                    HotelContainer.getRepository(applicationContext).refreshIfStale()

                Log.d("MealCart", "Refresh result: $result")
            } catch (e: Exception) {
                Log.e("MealCart", "Refresh failed: ${e.message}", e)
            }
        }
//        4.configure navigation
        bottomNavigationView.setOnItemSelectedListener {
                item->   when(item.itemId){
            R.id.bookingActivity ->{
                showCancelOrderDialog()
                true
            }
            R.id.mealCartActivity -> {
                refreshMealCart()
                true
            }
            R.id.checkOutActivity -> {
                goToCheckout()
                true
            }
            else->false

        }
        }
    }



    @RequiresApi(Build.VERSION_CODES.O)
    private fun refreshMealCart() {
        lifecycleScope.launch {
            try {
                HotelContainer.getRepository(applicationContext).refreshIfStale()
            } catch (e: Exception) {
                Log.e("MealCart", "Could not refresh catalogue", e)
            }
        }

        adapter.notifyDataSetChanged()

    }

    private fun showCancelOrderDialog() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Cancel")
        builder.setMessage("Confirm to Cancel Order")
        builder.setPositiveButton("Yes"){
            dialog, which->
            startActivity(Intent(this,BookingActivity::class.java))
        }
    builder.setNegativeButton("No") {
        dialog, which->
        dialog.dismiss()
    }
    builder.show()
    }

    //fetching data from the api
     private suspend fun getAllData() {
            //get an instance of our API SERVICE Through the retrofitInstance Object
            val apiService = RetrofitInstance.api
    //make an asynchronous call to the APi to get a list of burgers, which uses an anonymous callback to handle the response
        lifecycleScope.launch {
            try {
                val response = apiService.getAllBurgers()

                if (response.isSuccessful) {
                    val burgers = response.body().orEmpty()

                    // Process the returned burgers
                } else {
                    Log.e("HotelApp", "API error: ${response.code()}")
                }

            } catch (e: IOException) {
                Log.e("HotelApp", "Network error: ${e.message}")
            } catch (e: Exception) {
                Log.e("HotelApp", "Unexpected error: ${e.message}")
            }
        }

        }

//using ActivityResult API for navigating to checkout and potentially receiving a result
    private val checkOutActivityResultLauncher=registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()){
        result->
        if(result.resultCode== Activity.RESULT_OK){
            //CHECKOUT IS FINISHES AND THE USER INDICATES THEY WANT TO ADD MORE ITEMS
            //THEY ARE NOW BACK ON THE MEALCART SCRENN
            //THE CARTITEMS LIST IN MEALCART STILL HOLDS THE ITEMS THEY HAD BEFORE
            //THEY CAN NOW ADD MORE ITEMS TO THIS LIST BY INTERACTING WITH THE UI
            Log.d("MealCart","Returned from Checkout with RESULT_OK. User can add more items.")
        } else{
            Log.d("MealCart","Returned from checkout with result code: ${result.resultCode}")
        }
}

    private fun goToCheckout(){
        if(cartItems.isNotEmpty()){
            for(cartItem in cartItems){
                Log.d("MealCart","CartItem:${cartItem.burger.name}, Quantity:${cartItem.quantity}")
            //debugging:check if images list is null
                if(cartItem.burger.images== null) {
                    Log.e("MealCart", "Error:images list is null for burger: ${cartItem.burger.name}")
                }else{
                    Log.d("MealCart", "Number of images for:${cartItem.burger.images.size}")
                }
              //debugging:check if data list is nul
                if(cartItem.burger == null) {
                    Log.e("MealCart","Error: data list is null for burger:${cartItem.burger}")
                } else{
                    Log.d("MealCart", "Number of data for ${cartItem.burger.name}: ${cartItem.burger.images?.size}")
                }

            }
            val intent= Intent(this, CheckOut::class.java)
            intent.putParcelableArrayListExtra("cartItems",ArrayList(cartItems))
           checkOutActivityResultLauncher.launch(intent)
        }else{
            Toast.makeText(this, "Your cart is empty", Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("This method has been deprecated in favor of using the\n      {@link OnBackPressedDispatcher} via {@link #getOnBackPressedDispatcher()}.\n      The OnBackPressedDispatcher controls how back button events are dispatched\n      to one or more {@link OnBackPressedCallback} objects.")
    @SuppressLint("MissingSuperCall")
    override fun onBackPressed() {
        showCancelOrderDialog()
    }

    }
//the goToCheckout function is the only launch point
//in setting up the recycler view the lambda function is called
//the correct flow is
// 1)user clicks addtocart on an item in the recycler view
//the pizzadessertadapter click listener calls the lambda in the mealcart.kt
//the lambda updated the cartItemList
//user clicks proceed to cart
//go to checkout is  called
//checkout activity is launched with the entire cartItemsList