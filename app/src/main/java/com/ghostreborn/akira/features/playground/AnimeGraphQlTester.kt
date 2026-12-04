package com.ghostreborn.akira.features.playground

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private const val MKISSA_GRAPHQL_URL = "https://api.mkissa.net/api"

private data class AnimeQueryPreset(
    val label: String,
    val document: String,
    val defaultVariables: String,
    val description: String,
    val contentLane: String? = null
)

private val animeQueryPresets = listOf(
    AnimeQueryPreset(
        label = "Anime catalog · shows",
        document = """
            query Shows(${'$'}search: SearchInput, ${'$'}limit: Int, ${'$'}page: Int) {
              shows(search: ${'$'}search, limit: ${'$'}limit, page: ${'$'}page) {
                pageInfo {
                  total
                }
                edges {
                  _id
                  name
                  englishName
                  nativeName
                  thumbnail
                  airedStart
                  isAdult
                  adultAssetsHidden
                  availableEpisodes
                }
              }
            }
        """.trimIndent(),
        defaultVariables = """{
  "search": {},
  "limit": 20,
  "page": 1
}""",
        description = "Anime catalog. The shows field is anime-specific; pagination uses limit and page."
    ),
    AnimeQueryPreset(
        label = "Anime details · show",
        document = """
            query Show(${'$'}_id: String!, ${'$'}search: SearchInput) {
              show(_id: ${'$'}_id, search: ${'$'}search) {
                _id
                name
                englishName
                nativeName
                description
                thumbnail
                thumbnails
                genres
                status
                altNames
                averageScore
                malId
                aniListId
                rating
                broadcastInterval
                banner
                airedStart
                airedEnd
                studios
                countryOfOrigin
                franchiseKey
                availableEpisodes
                availableEpisodesDetail
                prevideos
                nameOnlyString
                isAdult
                adultAssetsHidden
                tags
              }
            }
        """.trimIndent(),
        defaultVariables = """{
  "_id": "",
  "search": {}
}""",
        description = "Fetch an anime by its Mkissa show _id. Replace the empty _id before running."
    ),
    AnimeQueryPreset(
        label = "Airing schedule",
        document = """
            query AiringSchedule(${'$'}weekOffset: Int) {
              airingSchedule(weekOffset: ${'$'}weekOffset) {
                fetchedAt
                weekStartUnix
                weekEndUnix
                weekLabel
                timezone
                source
                totalEntries
                matchedShows
                days {
                  dayKey
                  dayIndex
                  entries {
                    scheduleId
                    aniListId
                    airingAt
                    episode
                    source
                    matchedInDb
                    media {
                      id
                      format
                      title
                      coverImage
                    }
                    show {
                      _id
                      name
                      englishName
                      thumbnail
                      score
                      availableEpisodes
                      lastEpisodeTimestamp
                    }
                  }
                }
              }
            }
        """.trimIndent(),
        defaultVariables = """{
  "weekOffset": 0
}""",
        description = "Anime airing entries for the selected week offset."
    ),
    AnimeQueryPreset(
        label = "Anime episode streams · encrypted",
        document = """
            query Episode(
              $showId: String!
              $translationType: VaildTranslationTypeEnumType!
              $episodeString: String!
            ) {
              episode(
                showId: $showId
                translationType: $translationType
                episodeString: $episodeString
              ) {
                episodeString
                uploadDate
                sourceUrls
                thumbnail
                notes
                episodeInfo {
                  notes
                  thumbnails
                  tbObj {
                    u
                    sm
                    md
                    ts
                  }
                  uploadDates
                  vidInforssub
                  vidInforsdub
                  vidInforsraw
                  description
                }
                versionFix
              }
            }
        """.trimIndent(),
        defaultVariables = """{
  "showId": "9NdrgcZjsp7HEJ5oK",
  "translationType": "sub",
  "episodeString": "1"
}""",
        description = "Fetch and decrypt an episode response. Inspect sourceUrls and subtitle/dub/raw provider records.",
        contentLane = MkissaCryptoEngine.EPISODE_LANE
    )
)

@Composable
fun AnimeGraphQlTester(
    modifier: Modifier = Modifier,
    presetIndex: Int = 0
) {
    val context = LocalContext.current
    val selected = animeQueryPresets.getOrElse(presetIndex) { animeQueryPresets[0] }
    var variables by remember(presetIndex) { mutableStateOf(selected.defaultVariables) }
    var response by remember(presetIndex) { mutableStateOf("Run a query to see the GraphQL response.") }
    var isLoading by remember { mutableStateOf(false) }
    var httpStatus by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(selected.description, style = MaterialTheme.typography.bodySmall)
        Text("Variables (JSON)", style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(
            value = variables,
            onValueChange = { variables = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4,
            maxLines = 8
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !isLoading,
                onClick = {
                    val parsedVariables = try {
                        JSONObject(variables)
                    } catch (error: Exception) {
                        response = "Invalid variables JSON: ${error.message}"
                        null
                    }

                    if (parsedVariables != null) {
                        isLoading = true
                        response = "Request in progress…"
                        httpStatus = null
                        executeAnimeGraphQl(
                            context = context,
                            document = selected.document,
                            variables = parsedVariables,
                            contentLane = selected.contentLane,
                            onComplete = { status, body ->
                                httpStatus = status
                                response = body
                                isLoading = false
                            }
                        )
                    }
                }
            ) {
                Text("Execute")
            }
            OutlinedButton(
                onClick = {
                    variables = selected.defaultVariables
                    response = "Variables reset. Run the query to execute it."
                    httpStatus = null
                }
            ) {
                Text("Reset variables")
            }
        }

        if (isLoading) {
            CircularProgressIndicator()
        }

        httpStatus?.let {
            Text("HTTP status: $it", style = MaterialTheme.typography.labelMedium)
        }

        Text("Response", style = MaterialTheme.typography.titleSmall)
        SelectionContainer {
            Text(
                response,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun executeAnimeGraphQl(
    context: android.content.Context,
    document: String,
    variables: JSONObject,
    contentLane: String? = null,
    onComplete: (Int?, String) -> Unit
) {
    thread(name = "mkissa-anime-graphql") {
        val result = try {
            if (contentLane == MkissaCryptoEngine.EPISODE_LANE) {
                MkissaEpisodeGraphQlClient.execute(context, document, variables)
            } else {
                executePlainAnimeGraphQl(document, variables)
            }
        } catch (error: Exception) {
            null to ("Request failed: " + (error.message ?: error.javaClass.simpleName))
        }
        Handler(Looper.getMainLooper()).post { onComplete(result.first, result.second) }
    }
}

private fun executePlainAnimeGraphQl(document: String, variables: JSONObject): Pair<Int, String> {
    var connection: HttpURLConnection? = null
    try {
        connection = (URL(MKISSA_GRAPHQL_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        val payload = JSONObject().put("query", document).put("variables", variables).toString()
        connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
        val status = connection.responseCode
        val stream = if (status in 200..399) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val formatted = try {
            JSONObject(body).toString(2)
        } catch (_: Exception) {
            body.ifBlank { "The server returned an empty response." }
        }
        return status to formatted
    } finally {
        connection?.disconnect()
    }
}
