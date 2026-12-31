package com.ella.music.data.remote

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavidromeLyricsParserTest {

    @Test
    fun parsesEnhancedCueLinesWithWordTimingsAndCompanions() {
        val json = JSONObject(
            """
            {
              "subsonic-response": {
                "status": "ok",
                "lyricsList": {
                  "structuredLyrics": [
                    {
                      "kind": "main",
                      "lang": "eng",
                      "synced": true,
                      "agents": [
                        {"id": "v1", "role": "main", "name": "Lead"},
                        {"id": "v2", "role": "person", "name": "Guest"},
                        {"id": "bg", "role": "background"}
                      ],
                      "line": [
                        {"start": 1000, "value": "Hello world"},
                        {"start": 4000, "value": "Second line"}
                      ],
                      "cueLine": [
                        {
                          "index": 0,
                          "start": 1000,
                          "end": 2600,
                          "value": "Hello world",
                          "agentId": "v1",
                          "cue": [
                            {"start": 1000, "end": 1700, "value": "Hello "},
                            {"start": 1700, "end": 2600, "value": "world"}
                          ]
                        },
                        {
                          "index": 0,
                          "start": 2000,
                          "end": 2800,
                          "value": "oh yeah",
                          "agentId": "bg",
                          "cue": [
                            {"start": 2000, "end": 2400, "value": "oh "},
                            {"start": 2400, "end": 2800, "value": "yeah"}
                          ]
                        },
                        {
                          "index": 1,
                          "start": 4000,
                          "end": 5500,
                          "value": "Second line",
                          "agentId": "v2",
                          "cue": [
                            {"start": 4000, "end": 4800, "value": "Second "},
                            {"start": 4800, "end": 5500, "value": "line"}
                          ]
                        }
                      ]
                    },
                    {
                      "kind": "translation",
                      "lang": "zho",
                      "synced": true,
                      "line": [
                        {"start": 1020, "value": "你好世界"},
                        {"start": 4000, "value": "第二行"}
                      ]
                    },
                    {
                      "kind": "transliteration",
                      "lang": "eng",
                      "synced": true,
                      "line": [
                        {"start": 1000, "value": "he-lo werld"},
                        {"start": 4000, "value": "se-kond lain"}
                      ]
                    }
                  ]
                }
              }
            }
            """.trimIndent()
        )

        val lyrics = parseSubsonicStructuredLyrics(json)
        assertNotNull(lyrics)
        assertEquals(2, lyrics!!.size)

        val first = lyrics[0]
        assertEquals(1000L, first.timeMs)
        assertEquals(2600L, first.endMs)
        assertEquals("Hello world", first.text)
        assertEquals("v1", first.agent)
        assertEquals("Lead", first.agentName)
        assertTrue(first.hasExplicitWordTiming)
        assertEquals(2, first.words.size)
        assertEquals("Hello ", first.words[0].text)
        assertEquals(1000L, first.words[0].startMs)
        assertEquals(1700L, first.words[0].endMs)
        assertEquals("world", first.words[1].text)
        assertEquals("oh yeah", first.backgroundText)
        assertEquals(2, first.backgroundWords.size)
        assertEquals("你好世界", first.translation)
        assertEquals("he-lo werld", first.pronunciation)

        val second = lyrics[1]
        assertEquals(4000L, second.timeMs)
        assertEquals("v2", second.agent)
        assertEquals("第二行", second.translation)
        assertEquals("se-kond lain", second.pronunciation)
    }

    @Test
    fun parsesSyncedLineLevelLyricsWhenCueLineAbsent() {
        val json = JSONObject(
            """
            {
              "subsonic-response": {
                "status": "ok",
                "lyricsList": {
                  "structuredLyrics": [
                    {
                      "lang": "zho",
                      "synced": true,
                      "line": [
                        {"start": 500, "end": 1600, "value": "第一句"},
                        {"start": 3500, "value": "第二句"}
                      ]
                    }
                  ]
                }
              }
            }
            """.trimIndent()
        )

        val lyrics = parseSubsonicStructuredLyrics(json)
        assertNotNull(lyrics)
        assertEquals(2, lyrics!!.size)
        assertEquals(500L, lyrics[0].timeMs)
        assertEquals(1600L, lyrics[0].endMs)
        assertEquals("第一句", lyrics[0].text)
        assertFalse(lyrics[0].hasExplicitWordTiming)
        assertEquals(3500L, lyrics[1].timeMs)
        assertEquals("第二句", lyrics[1].text)
    }

    @Test
    fun keepsLineEndBesideAnIndependentlyTimedVocal() {
        val json = JSONObject(
            """
            {"subsonic-response":{"lyricsList":{"structuredLyrics":[{
                "synced":true,
                "line":[{"start":100,"value":"Hi"},{"start":2000,"end":3500,"value":"Next line"}],
                "cueLine":[{"index":0,"start":100,"end":800,"value":"Hi",
                            "cue":[{"start":100,"end":800,"value":"Hi"}]}]
            }]}}}
            """.trimIndent()
        )
        val lyrics = parseSubsonicStructuredLyrics(json)!!
        assertEquals(3500L, lyrics[1].endMs)
        assertFalse(lyrics[1].hasExplicitWordTiming)
    }

    @Test
    fun parsesUnsyncedLyricsWithSyntheticSpacing() {
        val json = JSONObject(
            """
            {
              "subsonic-response": {
                "status": "ok",
                "lyricsList": {
                  "structuredLyrics": [
                    {
                      "lang": "eng",
                      "synced": false,
                      "line": [
                        {"value": "Line A"},
                        {"value": "Line B"}
                      ]
                    }
                  ]
                }
              }
            }
            """.trimIndent()
        )

        val lyrics = parseSubsonicStructuredLyrics(json)
        assertNotNull(lyrics)
        assertEquals(2, lyrics!!.size)
        assertEquals(0L, lyrics[0].timeMs)
        assertEquals(3000L, lyrics[1].timeMs)
    }
}
