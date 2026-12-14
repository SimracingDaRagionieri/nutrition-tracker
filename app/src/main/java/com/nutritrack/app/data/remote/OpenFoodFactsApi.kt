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
import retrofit2.http.Url
import kotlinx.serialization.json.JsonArray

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

    /**
     * Search-a-licious: motore full-text attuale di Open Food Facts, più veloce e meno soggetto
     * a sovraccarico della ricerca classica cgi/search.pl (che risponde spesso 503).
     */
    @GET
    suspend fun searchNew(
        @Url url: String = SEARCH_URL,
        @Query("q") q: String,
        @Query("page_size") pageSize: Int = 25,
        @Query("langs") langs: String = "it,en",
        @Query("fields") fields: String = FIELDS,
    ): OffSearchHitsResponse

    companion object {
        const val SEARCH_URL = "https://search.openfoodfacts.org/search"
        const val BASE_URL = "https://world.openfoodfacts.org/"
        const val FIELDS = "code,product_name,product_name_it,brands,nutriments,serving_quantity,allergens_tags,traces_tags"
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
data class OffSearchHitsResponse(
    val hits: List<OffSearchHit> = emptyList(),
)

/** Risultato Search-a-licious: "brands" può essere una lista invece che una stringa. */
@Serializable
data class OffSearchHit(
    val code: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("product_name_it") val productNameIt: String? = null,
    val brands: JsonElement? = null,
    val nutriments: JsonObject? = null,
    @SerialName("serving_quantity") val servingQuantity: JsonElement? = null,
    @SerialName("allergens_tags") val allergensTags: List<String>? = null,
    @SerialName("traces_tags") val tracesTags: List<String>? = null,
) {
    fun toProduct(): OffProduct = OffProduct(
        code = code,
        productName = productName,
        productNameIt = productNameIt,
        brands = when (brands) {
            is JsonArray -> brands.mapNotNull { (it as? JsonPrimitive)?.content }.joinToString(",")
            is JsonPrimitive -> brands.content
            else -> null
        },
        nutriments = nutriments,
        servingQuantity = servingQuantity,
        allergensTags = allergensTags,
        tracesTags = tracesTags,
    )
}

@Serializable
data class OffProduct(
    val code: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("product_name_it") val productNameIt: String? = null,
    val brands: String? = null,
    val nutriments: JsonObject? = null,
    @SerialName("serving_quantity") val servingQuantity: JsonElement? = null,
    @SerialName("allergens_tags") val allergensTags: List<String>? = null,
    @SerialName("traces_tags") val tracesTags: List<String>? = null,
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
    val sugars100: Double? get() = num("sugars_100g")
    val salt100: Double? get() = num("salt_100g") ?: num("sodium_100g")?.let { it * 2.5 }

    /**
     * Allergeni dichiarati + tracce (approccio prudente). Lista vuota su OFF spesso significa
     * "non compilato", quindi viene trattata come dato non noto (null).
     */
    val allergenSet: Set<com.nutritrack.app.domain.model.Allergen>?
        get() {
            val tags = allergensTags.orEmpty() + tracesTags.orEmpty()
            if (tags.isEmpty()) return null
            return com.nutritrack.app.domain.model.Allergen.fromOffTags(tags)
        }

    val serving: Double?
        get() {
            val p = servingQuantity as? JsonPrimitive ?: return null
            return (p.doubleOrNull ?: p.content.toDoubleOrNull())?.takeIf { it > 0 }
        }
}
