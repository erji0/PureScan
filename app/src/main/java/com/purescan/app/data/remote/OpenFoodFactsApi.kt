package com.purescan.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path

interface OpenFoodFactsApi {

    @GET("api/v2/product/{barcode}.json")
    suspend fun getProductByBarcode(
        @Path("barcode") barcode: String
    ): OpenFoodFactsResponse
}

@Serializable
data class OpenFoodFactsResponse(
    val status: Int = 0,
    val code: String? = null,
    val product: OpenFoodFactsProduct? = null
)

@Serializable
data class OpenFoodFactsProduct(
    @SerialName("product_name_zh")
    val productNameZh: String? = null,
    @SerialName("product_name")
    val productName: String? = null,
    val brands: String? = null,
    val categories: String? = null,
    @SerialName("ingredients_text_zh")
    val ingredientsTextZh: String? = null,
    @SerialName("ingredients_text")
    val ingredientsText: String? = null,
    @SerialName("image_front_small_url")
    val imageFrontSmallUrl: String? = null
) {
    fun bestName(): String = (productNameZh?.takeIf { it.isNotBlank() }
        ?: productName?.takeIf { it.isNotBlank() }
        ?: "未知条码商品").trim()

    fun bestIngredients(): String = (ingredientsTextZh?.takeIf { it.isNotBlank() }
        ?: ingredientsText?.takeIf { it.isNotBlank() }
        ?: "").trim()
}
