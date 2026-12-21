package com.euthopiar.core.util

import androidx.compose.runtime.Immutable
import com.euthopiar.core.model.CastMember
import com.euthopiar.core.model.MediaDetail
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaTrailer
import com.euthopiar.core.model.MediaType
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

@Immutable
data class PersonProfile(
    val id: String,
    val name: String,
    val biography: String?,
    val knownForDepartment: String?,
    val profileUrl: String?,
    val birthday: String?,
    val deathday: String?,
    val placeOfBirth: String?,
    val knownFor: List<MediaItem>
)

@Immutable
data class SeasonExtras(
    val seasonPosterUrl: String?,
    val episodeRatings: Map<Int, String>
)

@Immutable
data class BrandBadgeItem(
    val id: Int,
    val name: String,
    val logoUrl: String?
)

@Immutable
data class MediaProviderBranding(
    val studios: List<BrandBadgeItem> = emptyList(),
    val networks: List<BrandBadgeItem> = emptyList(),
    val watchProviders: List<BrandBadgeItem> = emptyList(),
    val region: String = "US"
) {
    val isEmpty: Boolean
        get() = studios.isEmpty() && networks.isEmpty() && watchProviders.isEmpty()
}

/**
 * Additive TMDB person, season extras (poster + episode ratings), studio/OTT branding,
 * and YouTube oEmbed title client kept separate from the protected TmdbBridge.
 */
object TmdbMediaExtrasClient {

    private const val MAX_PERSON_CACHE = 64
    private const val MAX_SEASON_CACHE = 64
    private const val MAX_BRANDING_CACHE = 64
    private const val MAX_TITLE_CACHE = 200
    private val json = Json { ignoreUnknownKeys = true }

    private val defaultHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val personCacheLock = Any()
    private val personCache = object : LinkedHashMap<String, PersonProfile>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PersonProfile>?): Boolean =
            size > MAX_PERSON_CACHE
    }

    private val seasonCacheLock = Any()
    private val seasonCache = object : LinkedHashMap<String, SeasonExtras>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SeasonExtras>?): Boolean =
            size > MAX_SEASON_CACHE
    }

    private val brandingCacheLock = Any()
    private val brandingCache = object : LinkedHashMap<String, MediaProviderBranding>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MediaProviderBranding>?): Boolean =
            size > MAX_BRANDING_CACHE
    }

    private val imdbToTmdbCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    private val youtubeTitleCacheLock = Any()
    private val youtubeTitleCache = object : LinkedHashMap<String, String>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > MAX_TITLE_CACHE
    }

    private val youtubeIdRegex = Regex("""^[A-Za-z0-9_-]{11}$""")
    private val youtubeWatchRegex = Regex("""(?:v=|youtu\.be/|embed/|shorts/)([A-Za-z0-9_-]{11})""")

    fun extractYoutubeKey(urlOrKey: String?): String? {
        val trimmed = urlOrKey?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (youtubeIdRegex.matches(trimmed)) return trimmed
        return youtubeWatchRegex.find(trimmed)?.groupValues?.getOrNull(1)
    }

    fun youtubeThumbnailUrl(key: String): String =
        "https://img.youtube.com/vi/$key/hqdefault.jpg"

    fun resolveTrailers(detail: MediaDetail): List<MediaTrailer> {
        if (detail.trailers.isNotEmpty()) {
            return detail.trailers.distinctBy { it.youtubeKey ?: it.url }
        }
        val singleUrl = detail.trailerUrl?.takeIf { it.isNotBlank() } ?: return emptyList()
        val key = extractYoutubeKey(singleUrl)
        return listOf(
            MediaTrailer(
                id = key ?: singleUrl,
                url = singleUrl,
                title = "Official Trailer",
                type = "Trailer",
                thumbnailUrl = key?.let(::youtubeThumbnailUrl) ?: detail.backdropUrl,
                youtubeKey = key
            )
        )
    }

    suspend fun fetchPersonProfile(
        castMember: CastMember,
        client: OkHttpClient = defaultHttpClient
    ): PersonProfile? = withContext(Dispatchers.IO) {
        val cleanId = castMember.id.trim()
        val cleanName = castMember.name.trim()
        if (cleanId.isBlank() && cleanName.isBlank()) return@withContext null

        val isNumericId = cleanId.isNotEmpty() && cleanId.all { it.isDigit() }
        val cacheKey = if (isNumericId) "id:$cleanId" else "name:${cleanName.lowercase(Locale.US)}"
        synchronized(personCacheLock) {
            personCache[cacheKey]?.let { return@withContext it }
        }

        val apiKey = TmdbBridge.DEFAULT_API_KEY
        val resolvedId = if (isNumericId) {
            cleanId
        } else {
            searchPersonId(cleanName, apiKey, client) ?: return@withContext null
        }

        val numericCacheKey = "id:$resolvedId"
        synchronized(personCacheLock) {
            personCache[numericCacheKey]?.let { hit ->
                personCache[cacheKey] = hit
                return@withContext hit
            }
        }

        val url = appendApiKey(
            "${TmdbBridge.BASE_URL}/person/$resolvedId?append_to_response=combined_credits&language=en-US",
            apiKey
        )
        val body = executeGet(url, client) ?: return@withContext null
        val profile = parsePersonProfile(body, castMember) ?: return@withContext null

        synchronized(personCacheLock) {
            personCache[numericCacheKey] = profile
            personCache[cacheKey] = profile
        }
        profile
    }

    suspend fun fetchSeasonExtras(
        mediaId: String,
        imdbId: String?,
        seasonNumber: Int,
        client: OkHttpClient = defaultHttpClient
    ): SeasonExtras? = withContext(Dispatchers.IO) {
        if (seasonNumber <= 0) return@withContext null
        val apiKey = TmdbBridge.DEFAULT_API_KEY
        val tmdbId = resolveTmdbId(mediaId, imdbId, isTv = true, apiKey = apiKey, client = client)
            ?: return@withContext null

        val cacheKey = "$tmdbId:$seasonNumber"
        synchronized(seasonCacheLock) {
            seasonCache[cacheKey]?.let { return@withContext it }
        }

        val url = appendApiKey(
            "${TmdbBridge.BASE_URL}/tv/$tmdbId/season/$seasonNumber?language=en-US",
            apiKey
        )
        val body = executeGet(url, client) ?: return@withContext null
        val extras = parseSeasonExtras(body) ?: return@withContext null

        synchronized(seasonCacheLock) {
            seasonCache[cacheKey] = extras
        }
        extras
    }

    suspend fun fetchMediaBranding(
        mediaId: String,
        imdbId: String?,
        type: MediaType,
        region: String = defaultWatchRegion(),
        client: OkHttpClient = defaultHttpClient
    ): MediaProviderBranding? = withContext(Dispatchers.IO) {
        if (type == MediaType.LIVE_TV) return@withContext null
        val isTv = type == MediaType.TV_SERIES || type == MediaType.ANIME
        val kind = if (isTv) "tv" else "movie"
        val normRegion = region.trim().uppercase(Locale.US).takeIf { it.length == 2 } ?: "US"
        val apiKey = TmdbBridge.DEFAULT_API_KEY
        val tmdbId = resolveTmdbId(mediaId, imdbId, isTv = isTv, apiKey = apiKey, client = client)
            ?: return@withContext null

        val cacheKey = "$kind:$tmdbId:$normRegion"
        synchronized(brandingCacheLock) {
            brandingCache[cacheKey]?.let { return@withContext it }
        }

        val url = appendApiKey(
            "${TmdbBridge.BASE_URL}/$kind/$tmdbId?append_to_response=watch/providers&language=en-US",
            apiKey
        )
        val body = executeGet(url, client) ?: return@withContext null
        val branding = parseMediaBranding(body, isTv = isTv, preferredRegion = normRegion)
            ?: return@withContext null

        synchronized(brandingCacheLock) {
            brandingCache[cacheKey] = branding
        }
        branding
    }

    private fun defaultWatchRegion(): String =
        Locale.getDefault().country.uppercase(Locale.US).takeIf { it.length == 2 } ?: "US"

    private fun resolveTmdbId(
        mediaId: String,
        imdbId: String?,
        isTv: Boolean,
        apiKey: String,
        client: OkHttpClient
    ): String? {
        val cleanMediaId = mediaId.trim().removePrefix("tmdb:").removePrefix("tmdb/").substringBefore(':').substringBefore('/')
        val cleanImdbId = imdbId?.trim()?.takeIf { it.startsWith("tt", ignoreCase = true) }
            ?: cleanMediaId.takeIf { it.startsWith("tt", ignoreCase = true) }
        return when {
            cleanMediaId.isNotEmpty() && cleanMediaId.all { it.isDigit() } -> cleanMediaId
            cleanImdbId != null -> {
                val kind = if (isTv) "tv" else "movie"
                val key = "$kind:$cleanImdbId"
                imdbToTmdbCache[key] ?: findTmdbIdByImdb(cleanImdbId, isTv, apiKey, client)?.also {
                    imdbToTmdbCache[key] = it
                }
            }
            else -> null
        }
    }

    private fun findTmdbIdByImdb(
        imdbId: String,
        isTv: Boolean,
        apiKey: String,
        client: OkHttpClient
    ): String? {
        val url = appendApiKey(
            "${TmdbBridge.BASE_URL}/find/$imdbId?external_source=imdb_id",
            apiKey
        )
        val body = executeGet(url, client) ?: return null
        val field = if (isTv) "tv_results" else "movie_results"
        return runCatching {
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val results = root[field] as? JsonArray ?: return null
            results.filterIsInstance<JsonObject>().firstOrNull()?.nonBlankString("id")
        }.getOrNull()
    }

    internal fun parseMediaBranding(
        payload: String,
        isTv: Boolean,
        preferredRegion: String = "US"
    ): MediaProviderBranding? = runCatching {
        val root = json.parseToJsonElement(payload) as? JsonObject ?: return null

        fun parseCompanyList(arrayKey: String, limit: Int): List<BrandBadgeItem> {
            val arr = root[arrayKey] as? JsonArray ?: return emptyList()
            val seenNames = HashSet<String>()
            val parsed = arr.filterIsInstance<JsonObject>().mapNotNull { obj ->
                val name = obj.nonBlankString("name") ?: return@mapNotNull null
                if (!seenNames.add(name.lowercase(Locale.US))) return@mapNotNull null
                val id = (obj["id"] as? JsonPrimitive)?.intOrNull ?: name.hashCode()
                val logoUrl = obj.nonBlankString("logo_path")
                    ?.let { "https://image.tmdb.org/t/p/w185$it" }
                BrandBadgeItem(id = id, name = name, logoUrl = logoUrl)
            }
            return parsed
                .sortedByDescending { !it.logoUrl.isNullOrBlank() }
                .take(limit)
        }

        val studios = parseCompanyList("production_companies", limit = 3)
        val networks = if (isTv) parseCompanyList("networks", limit = 3) else emptyList()

        val watchResults = ((root["watch/providers"] as? JsonObject)?.get("results") as? JsonObject)
        val normRegion = preferredRegion.trim().uppercase(Locale.US).takeIf { it.length == 2 } ?: "US"

        fun extractProvidersForRegion(code: String): List<BrandBadgeItem> {
            val regionObj = watchResults?.get(code) as? JsonObject ?: return emptyList()
            val flatrate = (regionObj["flatrate"] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()
            val free = (regionObj["free"] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()
            val pool = if (flatrate.isNotEmpty()) flatrate else free
            val seen = HashSet<String>()
            return pool.mapNotNull { obj ->
                val name = obj.nonBlankString("provider_name") ?: return@mapNotNull null
                if (!seen.add(name.lowercase(Locale.US))) return@mapNotNull null
                val id = (obj["provider_id"] as? JsonPrimitive)?.intOrNull ?: name.hashCode()
                val logoUrl = obj.nonBlankString("logo_path")
                    ?.let { "https://image.tmdb.org/t/p/w92$it" }
                val priority = (obj["display_priority"] as? JsonPrimitive)?.intOrNull ?: 999
                Triple(priority, name, BrandBadgeItem(id = id, name = name, logoUrl = logoUrl))
            }
                .sortedBy { it.first }
                .take(4)
                .map { it.third }
        }

        val regionalProviders = extractProvidersForRegion(normRegion)
        val (resolvedRegion, watchProviders) = when {
            regionalProviders.isNotEmpty() -> normRegion to regionalProviders
            normRegion != "US" -> {
                val usProviders = extractProvidersForRegion("US")
                if (usProviders.isNotEmpty()) "US" to usProviders else normRegion to emptyList()
            }
            else -> normRegion to emptyList()
        }

        val result = MediaProviderBranding(
            studios = studios,
            networks = networks,
            watchProviders = watchProviders,
            region = resolvedRegion
        )
        if (result.isEmpty) null else result
    }.getOrNull()

    internal fun parseSeasonExtras(payload: String): SeasonExtras? = runCatching {
        val root = json.parseToJsonElement(payload) as? JsonObject ?: return null
        val posterUrl = root.nonBlankString("poster_path")
            ?.let { "https://image.tmdb.org/t/p/w342$it" }
        val ratings = LinkedHashMap<Int, String>()
        val episodes = root["episodes"] as? JsonArray
        if (episodes != null) {
            for (elem in episodes) {
                val ep = elem as? JsonObject ?: continue
                val epNum = (ep["episode_number"] as? JsonPrimitive)?.intOrNull ?: continue
                val voteAvg = (ep["vote_average"] as? JsonPrimitive)?.doubleOrNull ?: continue
                val voteCount = (ep["vote_count"] as? JsonPrimitive)?.intOrNull ?: 1
                if (voteAvg > 0.0 && voteCount > 0) {
                    ratings[epNum] = String.format(Locale.US, "%.1f", voteAvg)
                }
            }
        }
        if (posterUrl == null && ratings.isEmpty()) return null
        SeasonExtras(seasonPosterUrl = posterUrl, episodeRatings = ratings)
    }.getOrNull()

    suspend fun fetchYoutubeTitle(
        youtubeKey: String,
        client: OkHttpClient = defaultHttpClient
    ): String? = withContext(Dispatchers.IO) {
        val cleanKey = extractYoutubeKey(youtubeKey) ?: return@withContext null
        synchronized(youtubeTitleCacheLock) {
            youtubeTitleCache[cleanKey]?.let { return@withContext it }
        }
        val watchUrl = URLEncoder.encode("https://www.youtube.com/watch?v=$cleanKey", "UTF-8")
        val oembedUrl = "https://www.youtube.com/oembed?url=$watchUrl&format=json"
        val body = executeGet(oembedUrl, client) ?: return@withContext null
        val title = runCatching {
            val obj = json.parseToJsonElement(body) as? JsonObject
            obj.nonBlankString("title")
        }.getOrNull() ?: return@withContext null

        synchronized(youtubeTitleCacheLock) {
            youtubeTitleCache[cleanKey] = title
        }
        title
    }

    private fun searchPersonId(
        name: String,
        apiKey: String,
        client: OkHttpClient
    ): String? {
        if (name.isBlank()) return null
        val encoded = URLEncoder.encode(name, "UTF-8")
        val url = appendApiKey(
            "${TmdbBridge.BASE_URL}/search/person?query=$encoded&include_adult=false&language=en-US",
            apiKey
        )
        val body = executeGet(url, client) ?: return null
        return runCatching {
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val results = root["results"] as? JsonArray ?: return null
            val targetLower = name.lowercase(Locale.US)
            val best = results
                .filterIsInstance<JsonObject>()
                .sortedWith(
                    compareByDescending<JsonObject> { obj ->
                        val n = obj.nonBlankString("name")?.lowercase(Locale.US)
                        when {
                            n == targetLower -> 2
                            n?.contains(targetLower) == true -> 1
                            else -> 0
                        }
                    }.thenByDescending { obj ->
                        (obj["popularity"] as? JsonPrimitive)?.doubleOrNull ?: 0.0
                    }
                )
                .firstOrNull() ?: return null
            best.nonBlankString("id")
        }.getOrNull()
    }

    internal fun parsePersonProfile(
        payload: String,
        fallbackCast: CastMember
    ): PersonProfile? = runCatching {
        val root = json.parseToJsonElement(payload) as? JsonObject ?: return null
        val id = root.nonBlankString("id") ?: fallbackCast.id
        val name = root.nonBlankString("name") ?: fallbackCast.name
        val biography = root.nonBlankString("biography")
        val department = root.nonBlankString("known_for_department")
        val profileUrl = root.nonBlankString("profile_path")
            ?.let { "https://image.tmdb.org/t/p/w500$it" }
            ?: fallbackCast.profileUrl
        val birthday = root.nonBlankString("birthday")
        val deathday = root.nonBlankString("deathday")
        val placeOfBirth = root.nonBlankString("place_of_birth")

        val credits = root["combined_credits"] as? JsonObject
        val castCredits = (credits?.get("cast") as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()
        val crewCredits = (credits?.get("crew") as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()
        val primaryPool = if (
            castCredits.size >= 4 ||
            (!department.equals("Directing", ignoreCase = true) && !department.equals("Writing", ignoreCase = true))
        ) {
            castCredits
        } else {
            castCredits + crewCredits
        }

        val knownFor = rankKnownForCredits(primaryPool, limit = 12)
        PersonProfile(
            id = id,
            name = name,
            biography = biography,
            knownForDepartment = department,
            profileUrl = profileUrl,
            birthday = birthday,
            deathday = deathday,
            placeOfBirth = placeOfBirth,
            knownFor = knownFor
        )
    }.getOrNull()

    internal fun rankKnownForCredits(
        credits: List<JsonObject>,
        limit: Int = 12
    ): List<MediaItem> {
        data class ScoredCredit(val item: MediaItem, val score: Double)

        val seenKeys = HashSet<String>()
        val scored = ArrayList<ScoredCredit>(credits.size)

        for (obj in credits) {
            val mediaTypeRaw = obj.nonBlankString("media_type")?.lowercase(Locale.US) ?: continue
            if (mediaTypeRaw != "movie" && mediaTypeRaw != "tv") continue
            val tmdbId = obj.nonBlankString("id") ?: continue
            val dedupeKey = "$mediaTypeRaw:$tmdbId"
            if (!seenKeys.add(dedupeKey)) continue

            val posterPath = obj.nonBlankString("poster_path") ?: continue
            val title = obj.nonBlankString("title") ?: obj.nonBlankString("name") ?: continue
            val voteCount = (obj["vote_count"] as? JsonPrimitive)?.doubleOrNull ?: 0.0
            val popularity = (obj["popularity"] as? JsonPrimitive)?.doubleOrNull ?: 0.0
            val voteAvg = (obj["vote_average"] as? JsonPrimitive)?.doubleOrNull ?: 0.0
            val character = obj.nonBlankString("character")?.lowercase(Locale.US).orEmpty()

            val isTalkOrSelf = character.contains("self") ||
                character.contains("archive footage") ||
                character.contains("uncredited") ||
                character.contains("host") ||
                character.contains("guest")
            val episodeCount = (obj["episode_count"] as? JsonPrimitive)?.intOrNull ?: 1
            val genreIds = (obj["genre_ids"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.intOrNull }
                .orEmpty()
            val isTalkShow = 10767 in genreIds || 10763 in genreIds

            val penalty = when {
                isTalkShow -> 0.12
                isTalkOrSelf -> 0.35
                mediaTypeRaw == "tv" && episodeCount == 1 -> 0.55
                else -> 1.0
            }
            val score = (voteCount * 0.65 + popularity * 18.0) * penalty * (0.8 + (voteAvg / 50.0))

            val dateStr = obj.nonBlankString("release_date") ?: obj.nonBlankString("first_air_date")
            val year = dateStr?.take(4)?.toIntOrNull()
            val ratingText = if (voteAvg > 0.0 && voteCount >= 20) {
                String.format(Locale.US, "%.1f", voteAvg)
            } else null
            val backdropUrl = obj.nonBlankString("backdrop_path")
                ?.let { "https://image.tmdb.org/t/p/w780$it" }
            val mediaType = if (mediaTypeRaw == "tv") MediaType.TV_SERIES else MediaType.MOVIE

            scored.add(
                ScoredCredit(
                    item = MediaItem(
                        id = tmdbId,
                        title = title,
                        url = "tmdb:$mediaTypeRaw:$tmdbId",
                        posterUrl = "https://image.tmdb.org/t/p/w500$posterPath",
                        backdropUrl = backdropUrl,
                        type = mediaType,
                        year = year,
                        rating = ratingText,
                        provider = "tmdb"
                    ),
                    score = score
                )
            )
        }

        return scored
            .sortedByDescending { it.score }
            .take(limit)
            .map { it.item }
    }

    private fun executeGet(url: String, client: OkHttpClient): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", TmdbBridge.DEFAULT_USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string()?.takeIf { it.isNotBlank() } else null
        }
    }.getOrNull()

    private fun appendApiKey(url: String, apiKey: String): String {
        if (apiKey.isBlank()) return url
        val sep = if (url.contains("?")) "&" else "?"
        return "$url${sep}api_key=$apiKey"
    }

    private fun JsonObject?.nonBlankString(name: String): String? {
        val primitive = this?.get(name) as? JsonPrimitive ?: return null
        if (primitive is JsonNull) return null
        val content = primitive.contentOrNull?.trim()
        return if (content.isNullOrBlank() || content.equals("null", ignoreCase = true)) null else content
    }
}
