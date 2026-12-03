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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp

private const val MKISSA_GRAPHQL_URL = "https://api.mkissa.net/api"

private data class AnimeQueryPreset(
    val label: String,
    val document: String,
    val defaultVariables: String,
    val description: String
)

private val animeQueryPresets = listOf(
    AnimeQueryPreset(
        label = "Anime catalog · Works",
        document = """
            query Works($search: WorkSearch, $page: Int, $size: Int) {
              works(search: $search, page: $page, size: $size) {
                edges {
                  _id
                  name
                  englishName
                  nativeName
                  slug
                  mediaType
                  thumbnail
                  isAdult
                  releaseYear
                  genres
                  tags
                }
                pageInfo {
                  total
                  hasNextPage
                  nextPage
                  limit
                }
              }
            }
        """.trimIndent(),
        defaultVariables = """{
  "search": {},
  "page": 1,
  "size": 20
}""",
        description = "Catalog listing. WorkSearch filters are supplied through the variables editor."
    ),
    AnimeQueryPreset(
        label = "Anime details · Work",
        document = """
            query Work($_id: String!, $allowAdult: Boolean, $denyEcchi: Boolean) {
              work(_id: $_id, allowAdult: $allowAdult, denyEcchi: $denyEcchi) {
                _id
                name
                englishName
                nativeName
                slug
                mediaType
                description
                thumbnail
                thumbnails
                releaseYear
                genres
                tags
                catalogFormats
                franchiseKey
                franchiseName
                showId
                mangaId
                characterCount
                playlistCount
              }
            }
        """.trimIndent(),
        defaultVariables = """{
  "_id": "",
  "allowAdult": false,
  "denyEcchi": true
}""",
        description = "Fetch a work by its Mkissa _id. Replace the empty _id before running."
    ),
    AnimeQueryPreset(
        label = "Airing schedule",
        document = """
            query AiringSchedule($weekOffset: Int) {
              airingSchedule(weekOffset: $weekOffset) {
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
    )
)

@Composable
fun AnimeGraphQlTester(modifier: Modifier = Modifier) {
    var selectedIndex by remember { mutableStateOf(0) }
    var variables by remember { mutableStateOf(animeQueryPresets[0].defaultVariables) }
    var response by remember { mutableStateOf("Run a query to see the GraphQL response.") }
    var isLoading by remember { mutableStateOf(false) }
    var httpStatus by remember { mutableStateOf<Int?>(null) }

    val selected = animeQueryPresets[selectedIndex]

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Anime · Mkissa GraphQL", style = MaterialTheme.typography.titleMedium)
        Text(MKISSA_GRAPHQL_URL, style = MaterialTheme.typography.bodySmall)
        Text(
            "Choose an operation. The GraphQL documents are based on operations present in mkissa.zip.",
            style = MaterialTheme.typography.bodySmall
        )

        animeQueryPresets.forEachIndexed { index, preset ->
            if (index == selectedIndex) {
                Button(onClick = { }) { Text(preset.label) }
            } else {
                OutlinedButton(
                    onClick = {
                        selectedIndex = index
                        variables = preset.defaultVariables
                        response = "Run a query to see the GraphQL response."
                        httpStatus = null
                    }
                ) {
                    Text(preset.label)
                }
            }
        }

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
                            document = selected.document,
                            variables = parsedVariables,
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
        Text(
            response,
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))
    }
}

private fun executeAnimeGraphQl(
    document: String,
    variables: JSONObject,
    onComplete: (Int?, String) -> Unit
) {
    thread(name = "mkissa-anime-graphql") {
        var connection: HttpURLConnection? = null
        val result = try {
            connection = (URL(MKISSA_GRAPHQL_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }

            val payload = JSONObject()
                .put("query", document)
                .put("variables", variables)
                .toString()

            connection.outputStream.use { stream ->
                stream.write(payload.toByteArray(Charsets.UTF_8))
            }

            val status = connection.responseCode
            val stream = if (status in 200..399) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val formatted = try {
                JSONObject(body).toString(2)
            } catch (_: Exception) {
                body.ifBlank { "The server returned an empty response." }
            }
            status to formatted
        } catch (error: Exception) {
            null to "Request failed: ${error.message ?: error.javaClass.simpleName}"
        } finally {
            connection?.disconnect()
        }

        Handler(Looper.getMainLooper()).post {
            onComplete(result.first, result.second)
        }
    }
}
