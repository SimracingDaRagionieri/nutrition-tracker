package com.nutritrack.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** API pubbliche e gratuite di Open Food Facts (nessuna chiave richiesta). */
interface OpenFoodFactsApi {

    @GET("api/v2/product/{barcode}.json")
    suspend fun product(
        @Path("barcode") barcode: String,
        @Query("fields") fields: String = FIELDS,
    ): OffProductResponse

    @GET("cgi/search.pl")
    suspend fun search(
        @Query("search_terms") terms: String,
        @Query("search_simple") simple: Int = 1,
        @Query("action") action: String = "process",
        @Query("json") json: Int = 1,
        @Query("page_size") pageSize: Int = 25,
        @Query("fields") fields: String = FIELDS,
    ): OffSearchResponse

    companion object {
        const val BASE_URL = "https://world.openfoodfacts.org/"
        const val FIELDS = "code,product_name,product_name_it,brands,nutriments,serving_quantity"
    }
}

@Serializable
data class OffProductResponse(
    val status: Int = 0,
    val code: String? = null,
    val product: OffProduct? = null,
)

@Serializable
data class OffSearchResponse(
    val count: Int = 0,
    val products: List<OffProduct> = emptyList(),
)

@Serializable
data class OffProduct(
    val code: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("product_name_it") val productNameIt: String? = null,
    val brands: String? = null,
    val nutriments: JsonObject? = null,
    @SerialName("serving_quantity") val servingQuantity: JsonElement? = null,
) {
    private fun num(key: String): Double? {
        val el = nutriments?.get(key) as? JsonPrimitive ?: return null
        return el.doubleOrNull ?: el.content.replace(',', '.').toDoubleOrNull()
    }

    val name: String?
        get() = productNameIt?.takeIf { it.isNotBlank() } ?: productName?.takeIf { it.isNotBlank() }

    val kcal100: Double?
        get() = num("energy-kcal_100g") ?: num("energy_100g")?.let { it / 4.184 }

    val protein100: Double get() = num("proteins_100g") ?: 0.0
    val carbs100: Double get() = num("carbohydrates_100g") ?: 0.0
    val fat100: Double get() = num("fat_100g") ?: 0.0
    val fiber100: Double get() = num("fiber_100g") ?: 0.0

    val serving: Double?
        get() {
            val p = servingQuantity as? JsonPrimitive ?: return null
            return (p.doubleOrNull ?: p.content.toDoubleOrNull())?.takeIf { it > 0 }
        }
}
