package interfaces

import data.Burgers
import retrofit2.Response
import retrofit2.http.GET

interface Api {
@GET(".")
 suspend fun getAllBurgers() : Response<List<Burgers>>




}


