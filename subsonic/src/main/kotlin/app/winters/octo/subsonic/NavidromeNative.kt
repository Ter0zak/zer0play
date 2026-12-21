package app.winters.octo.subsonic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

// ter0music: what only Navidrome's own API (the one its web page uses) says.
// The Subsonic API gives every playlist a picture, an uploaded one or the
// album mosaic Navidrome makes, and does not say which; Navidrome's own
// playlist records do ("uploadedImage", from Navidrome 0.61). It signs in
// the way Navidrome's web page does, with the same name and password, to the
// same server. Neither the password nor the token is ever written anywhere.

private val NativeJson = Json { ignoreUnknownKeys = true }

// Signs in to Navidrome's own API with the account's name and password:
// its token, or null (an API key sign-in, not Navidrome, or no answer).
private fun SubsonicClient.nativeToken(): String? {
    val (user, password) = ter0SignIn() ?: return null
    val login = Request.Builder()
        .url(baseUrl.newBuilder().addPathSegments("auth/login").build())
        .post(buildJsonObject { put("username", user); put("password", password) }.toString().toByteArray().toRequestBody("application/json".toMediaType()))
        .build()
    return ter0Http.newCall(login).execute().use { response ->
        if (!response.isSuccessful) return null
        (NativeJson.parseToJsonElement(response.body.string()) as? JsonObject)?.get("token")?.jsonPrimitive?.contentOrNull
    }
}

// How a change to a playlist's picture went: done, refused (Navidrome lets
// only admins upload pictures unless EnableArtworkUpload is on, and only to
// their own playlists), or failed (no sign-in, no answer, not Navidrome).
enum class PictureChange { Done, Refused, Failed }

// Uploads `bytes` (a JPEG, PNG, WebP or GIF) as the playlist's own picture,
// as Navidrome's web page does: POST /api/playlist/{id}/image, field "image".
suspend fun SubsonicClient.setPlaylistPicture(id: String, bytes: ByteArray, fileName: String): PictureChange = setPicture("playlist", id, bytes, fileName)

suspend fun SubsonicClient.setArtistPicture(id: String, bytes: ByteArray, fileName: String): PictureChange =
    setPicture("artist", id, bytes, fileName)

private suspend fun SubsonicClient.setPicture(entity: String, id: String, bytes: ByteArray, fileName: String): PictureChange =
    pictureCall(entity, id) { url ->
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("image", fileName, bytes.toRequestBody("application/octet-stream".toMediaType()))
            .build()
        Request.Builder().url(url).post(body)
    }

// Takes the playlist's own picture away: Navidrome's made one shows again.
suspend fun SubsonicClient.removePlaylistPicture(id: String): PictureChange = pictureCall("playlist", id) { url -> Request.Builder().url(url).delete() }

suspend fun SubsonicClient.removeArtistPicture(id: String): PictureChange =
    pictureCall("artist", id) { url -> Request.Builder().url(url).delete() }

private suspend fun SubsonicClient.pictureCall(entity: String, id: String, request: (okhttp3.HttpUrl) -> Request.Builder): PictureChange = withContext(Dispatchers.IO) {
    runCatching {
        val token = nativeToken() ?: return@runCatching PictureChange.Failed
        val url = baseUrl.newBuilder().addPathSegment("api").addPathSegment(entity).addPathSegment(id).addPathSegment("image").build()
        ter0Http.newCall(request(url).header("x-nd-authorization", "Bearer $token").build()).execute().use { response ->
            when {
                response.isSuccessful -> PictureChange.Done
                response.code == 403 -> PictureChange.Refused
                else -> PictureChange.Failed
            }
        }
    }.getOrElse {
        System.err.println("ter0music: artwork not changed (${it.javaClass.simpleName})")
        PictureChange.Failed
    }
}

// The ids of the playlists with a picture of their own (uploaded, or from
// an address), or null when the server doesn't say: not Navidrome, an
// older one, an API key sign-in, or no answer.
suspend fun SubsonicClient.playlistsWithOwnPicture(): Set<String>? = withContext(Dispatchers.IO) {
    runCatching {
        val token = nativeToken() ?: return@runCatching null
        val list = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments("api/playlist").addQueryParameter("_start", "0").addQueryParameter("_end", "100000").build())
            .header("x-nd-authorization", "Bearer $token")
            .build()
        ter0Http.newCall(list).execute().use { response ->
            if (!response.isSuccessful) return@runCatching null
            ownPictures(response.body.string())
        }
    }.getOrElse {
        // The kind of failure only: never the request, which carries the sign-in.
        System.err.println("ter0music: Navidrome's playlist pictures not read (${it.javaClass.simpleName})")
        null
    }
}

// The ids in Navidrome's playlist list whose picture is their own; null
// when the list is not one, or no record says either way (an older server).
fun ownPictures(body: String): Set<String>? {
    val records = NativeJson.parseToJsonElement(body) as? JsonArray ?: return null
    val objects = records.mapNotNull { it as? JsonObject }
    if (objects.none { "uploadedImage" in it }) return null
    return objects.filter { record ->
        listOf("uploadedImage", "externalImageUrl").any { !record[it]?.jsonPrimitive?.contentOrNull.isNullOrBlank() }
    }.mapNotNull { it["id"]?.jsonPrimitive?.contentOrNull }.toSet()
}

// Makes a smart playlist on Navidrome (`id` null), or changes one this app
// made, from Navidrome's own rules (all/any, sort, order, limit), as
// Navidrome's .nsp files hold them: POST /api/playlist, PUT
// /api/playlist/{id}. The playlist's id, or null with the reason.
suspend fun SubsonicClient.saveSmartPlaylist(id: String?, name: String, comment: String, rules: JsonObject): Pair<String?, PictureChange> = withContext(Dispatchers.IO) {
    runCatching {
        val token = nativeToken() ?: return@runCatching null to PictureChange.Failed
        val body = buildJsonObject {
            put("name", name)
            put("comment", comment)
            put("public", false)
            put("rules", rules)
        }.toString().toByteArray().toRequestBody("application/json".toMediaType())
        val url = baseUrl.newBuilder().addPathSegments("api/playlist").apply { if (id != null) addPathSegment(id) }.build()
        val request = Request.Builder().url(url).header("x-nd-authorization", "Bearer $token").apply { if (id != null) put(body) else post(body) }.build()
        ter0Http.newCall(request).execute().use { response ->
            when {
                response.isSuccessful -> {
                    val made = runCatching { (NativeJson.parseToJsonElement(response.body.string()) as? JsonObject)?.get("id")?.jsonPrimitive?.contentOrNull }.getOrNull()
                    (made ?: id) to PictureChange.Done
                }
                response.code == 403 -> null to PictureChange.Refused
                else -> null to PictureChange.Failed
            }
        }
    }.getOrElse {
        System.err.println("ter0music: the smart playlist not saved (${it.javaClass.simpleName})")
        null to PictureChange.Failed
    }
}

// Each album's fullest date as Navidrome's own records keep it (release,
// original or recording date, "2026-12-08", "2021-04" or "2021"): the
// Subsonic API gives only the year when an album has nothing but a DATE
// tag. Null when it can't be read.
suspend fun SubsonicClient.albumDates(): Map<String, String>? = withContext(Dispatchers.IO) {
    runCatching {
        val token = nativeToken() ?: return@runCatching null
        val list = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments("api/album").addQueryParameter("_start", "0").addQueryParameter("_end", "100000").build())
            .header("x-nd-authorization", "Bearer $token")
            .build()
        ter0Http.newCall(list).execute().use { response ->
            if (!response.isSuccessful) return@runCatching null
            fullestDates(response.body.string())
        }
    }.getOrElse {
        System.err.println("ter0music: Navidrome's album dates not read (${it.javaClass.simpleName})")
        null
    }
}

// The fullest of each record's releaseDate, originalDate and date.
fun fullestDates(body: String): Map<String, String>? {
    val records = NativeJson.parseToJsonElement(body) as? JsonArray ?: return null
    return records.mapNotNull { it as? JsonObject }.mapNotNull { record ->
        val id = record["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
        val best = listOf("releaseDate", "originalDate", "date")
            .mapNotNull { record[it]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }
            .maxByOrNull { it.count { c -> c == '-' } }
            ?: return@mapNotNull null
        id to best
    }.toMap()
}


// The rules of every smart playlist the account can see, by playlist id
// (Navidrome's own list, GET /api/playlist); null when it can't be read.
suspend fun SubsonicClient.smartPlaylistRules(): Map<String, JsonObject>? = withContext(Dispatchers.IO) {
    runCatching {
        val token = nativeToken() ?: return@runCatching null
        val list = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments("api/playlist").addQueryParameter("_start", "0").addQueryParameter("_end", "100000").build())
            .header("x-nd-authorization", "Bearer $token")
            .build()
        ter0Http.newCall(list).execute().use { response ->
            if (!response.isSuccessful) return@runCatching null
            smartRulesOf(response.body.string())
        }
    }.getOrElse {
        System.err.println("ter0music: smart playlist rules not read (${it.javaClass.simpleName})")
        null
    }
}

// The playlists in Navidrome's list that have rules.
fun smartRulesOf(body: String): Map<String, JsonObject> {
    val records = NativeJson.parseToJsonElement(body) as? JsonArray ?: return emptyMap()
    return records.mapNotNull { it as? JsonObject }.mapNotNull { record ->
        val id = record["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
        val rules = record["rules"] as? JsonObject ?: return@mapNotNull null
        if (rules["all"] == null && rules["any"] == null) null else id to rules
    }.toMap()
}
