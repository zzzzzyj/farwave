package dev.farwave.radio

import org.junit.Assert.*
import org.junit.Test

class CatalogTest {
    @Test fun presetsAreDistinctAndRoundTrip() {
        val all = Station.presets.mapIndexed { i,s -> s.copy(favorite = i==2) }
        assertEquals(14, all.size)
        assertEquals(all.size, all.map { it.url }.toSet().size)
        assertEquals(all,Catalog.parse(Catalog.encode(all)))
        assertTrue(all.all { validZone(it.zone) && validUrl(it.url) })
    }
    @Test fun chinesePresetsHaveStableHlsEndpoints() {
        assertEquals(9, Station.china.size)
        assertTrue(Station.china.all {
            it.group=="中国" && it.zone=="Asia/Shanghai" && it.city.isNotBlank() &&
                it.url.startsWith("https://") && it.url.endsWith(".m3u8")
        })
    }
    @Test fun upgradePreservesLibraryAndHonorsDeletions() {
        val edited = Station.china.first().copy(name="常听新闻",group="早上",favorite=true)
        val own = Station("我的台","https://example.org/live")
        val old = listOf(own,Station.presets.last(),edited)
        val upgraded = Catalog.upgrade(old,0)
        assertEquals(Station.china.drop(1)+old,upgraded)
        assertEquals(upgraded,Catalog.upgrade(upgraded,0))
        val afterDeletion = upgraded.dropLast(1)
        assertEquals(afterDeletion,Catalog.upgrade(afterDeletion,Catalog.VERSION))
    }
    @Test fun newInstallStartsWithChina() {
        assertEquals(Station.china,Station.presets.take(9))
        assertEquals("中国之声",Station.presets.first().name)
    }
    @Test fun existingCatalogReordersWithoutRestoringOrOverwriting() {
        val favorite = Station.presets.last().copy(favorite=true)
        val custom = Station("本地新闻","https://example.org/local",group="中国")
        val own = Station("私人分组","https://example.org/custom",group="我的")
        val renamed = Station.china[2].copy(name="北京台",favorite=true)
        val saved = listOf(favorite, custom, own, renamed)
        val ordered = listOf(custom,renamed,favorite,own)
        assertEquals(ordered,Catalog.upgrade(saved,1))
        assertEquals(ordered,Catalog.chinaFirst(ordered))
    }
    @Test fun playlistWithDuplicateAndUnsafeProtocol() {
        val list = Catalog.parse("\uFEFF#EXTM3U\r\n#EXTINF:-1 group-title=\"新闻\",测试台\n" +
            "https://example.org/fm.m3u8?token=1\nfile:///data/local\nhttps://example.org/fm.m3u8?token=1")
        assertEquals(listOf(Station("测试台","https://example.org/fm.m3u8?token=1",group="新闻")),list)
    }
    @Test fun plsCaseAndEquals() {
        assertEquals(Station("One","http://example.org/stream?x=1"),
            Catalog.parse("[playlist]\nTitle1=One\nFile1=http://example.org/stream?x=1").single())
    }
    @Test fun mergeHonorsEditsAndRestoresFavorites() {
        val one = Station.presets.first()
        val edited = one.copy(name="edited")
        val result = Catalog.merge(listOf(edited),listOf(one.copy(favorite=true)))
        assertEquals(listOf(edited.copy(favorite=true)), Catalog.merge(result,listOf(one)))
    }
    @Test fun wrapBothDirections() {
        assertEquals(4, wrapped(-1,5))
        assertEquals(1, wrapped(16,5))
        assertEquals(0, wrapped(-10,1))
    }
    @Test(expected = IllegalArgumentException::class)
    fun hlsSegmentsAreNotStations() {
        Catalog.parse("#EXTM3U\n#EXT-X-TARGETDURATION:5\nhttps://example.org/0.ts")
    }
    @Test fun validation() {
        assertFalse(validUrl("file:///radio"))
        assertFalse(validUrl("http://"))
        assertFalse(validUrl("javascript:alert(0)"))
        assertFalse(validZone("wrong/timezone"))
        assertTrue(validZone("Asia/Shanghai"))
    }
    @Test fun malformedTimezoneDoesNotBreakClock() {
        val s = Catalog.parse("""[{"name":"A","url":"https://example.org","zone":"Mars/Olympus"}]""").single()
        assertEquals("",s.zone)
        assertTrue(s.clock().matches(Regex("[0-9]{2}:[0-9]{2}")))
    }
}
