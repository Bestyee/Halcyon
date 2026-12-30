package com.ella.music.uilab

import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import com.ella.music.data.remote.RemoteMusicProvider

internal object UiLabFixtures {
    val lifeWillChange = Song(
        id = 1001L,
        title = "Life Will Change",
        artist = "目黒将司 • Lyn",
        album = "Persona 5 Original Soundtrack",
        albumId = 2001L,
        duration = 262_000L,
        path = "http://127.0.0.1:4533/rest/stream?id=demo-1",
        fileName = "Life Will Change.flac",
        fileSize = 48_600_000L,
        year = "2017",
        genre = "游戏原声",
        onlineSource = RemoteMusicProvider.Navidrome.id,
        onlineId = "demo-1"
    )

    val chiLing = Song(
        id = 1002L,
        title = "赤伶",
        artist = "HITA",
        album = "赤伶",
        albumId = 2002L,
        duration = 266_000L,
        path = "http://127.0.0.1:4533/rest/stream?id=demo-2",
        fileName = "赤伶.flac",
        fileSize = 80_700_000L,
        year = "2018",
        genre = "国风",
        onlineSource = RemoteMusicProvider.Navidrome.id,
        onlineId = "demo-2"
    )

    val throwAwayYourMask = Song(
        id = 1003L,
        title = "Throw Away Your Mask",
        artist = "目黒将司 • Lyn",
        album = "Persona 5 Royal Original Soundtrack",
        albumId = 2003L,
        duration = 238_000L,
        path = "http://127.0.0.1:4533/rest/stream?id=demo-3",
        fileName = "Throw Away Your Mask.flac",
        fileSize = 51_400_000L,
        year = "2020",
        genre = "游戏原声",
        onlineSource = RemoteMusicProvider.Navidrome.id,
        onlineId = "demo-3"
    )

    val sampleSongs: List<Song> = listOf(lifeWillChange, chiLing, throwAwayYourMask)

    val bilingualLyrics: List<LyricLine> = listOf(
        LyricLine(0L, "It's not a game", translation = "这不是一场游戏"),
        LyricLine(4_000L, "I'm not a robot AI challenging you", translation = "我不是在向你发起战斗的AI机器人"),
        LyricLine(8_500L, "I'm not a phantom", translation = "我真实存在"),
        LyricLine(12_000L, "I'm in your face and", translation = "离你近在咫尺"),
        LyricLine(16_000L, "I'm here to see it through", translation = "已经对你了若指掌"),
        LyricLine(20_500L, "Right before your eyes", translation = "就在你的眼前"),
        LyricLine(24_000L, "Watch us multiply", translation = "我们的队伍逐渐壮大"),
        LyricLine(28_000L, "Come to claim our rights.It's time!", translation = "来取回我们的权利 是时候了！"),
        LyricLine(32_500L, "As our power grows", translation = "我们的力量渐渐增强"),
        LyricLine(36_500L, "Tryin' to stop us shows", translation = "若试图停止我们的表演"),
        LyricLine(40_500L, "Might as well go try'n stop time", translation = "还不如试着去停止时间")
    )
}
