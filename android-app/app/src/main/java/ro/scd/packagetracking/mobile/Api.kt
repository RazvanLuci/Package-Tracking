package ro.scd.packagetracking.mobile

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ApiException(message: String) : Exception(message)

/** Minimal REST client. All calls are blocking: call them from a background thread. */
class Api(var baseUrl: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json".toMediaType()

    private fun call(request: Request): String {
        try {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val message = try {
                        JSONObject(text).optString("message", "Eroare ${response.code}")
                    } catch (e: Exception) {
                        "Eroare ${response.code}"
                    }
                    throw ApiException(message)
                }
                return text
            }
        } catch (e: IOException) {
            throw ApiException("Nu mă pot conecta la server (${baseUrl}). Verifică adresa și că serverul rulează.")
        }
    }

    private fun get(path: String) = call(Request.Builder().url(baseUrl.trimEnd('/') + "/api" + path).build())

    private fun post(path: String, body: JSONObject) = call(
        Request.Builder().url(baseUrl.trimEnd('/') + "/api" + path)
            .post(body.toString().toRequestBody(jsonType)).build()
    )

    /** Operation 1: view a parcel by tracking code. */
    fun track(code: String): JSONObject =
        JSONObject(get("/packages/track/" + URLEncoder.encode(code.trim(), "UTF-8")))

    fun customers(): JSONArray = JSONArray(get("/customers"))

    /** Operation 2: view the parcels of a customer, optionally filtered by status (filter applied via /search). */
    fun parcelsOf(customerId: Long, status: String?): JSONArray {
        var path = "/packages/search?customerId=$customerId"
        if (status != null) path += "&status=$status"
        return JSONArray(get(path))
    }

    /** Operation 3: send data to the server - change the status of a parcel. */
    fun updateStatus(parcelId: Long, status: String): JSONObject =
        JSONObject(post("/packages/$parcelId/status", JSONObject().put("status", status)))

    fun pay(parcelId: Long): JSONObject =
        JSONObject(post("/packages/$parcelId/pay", JSONObject().put("method", "CARD")))
}
