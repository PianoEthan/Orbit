package com.qx.orbit.bili.data.api

import com.qx.orbit.bili.data.model.Bangumi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BangumiEpisodeVipTest {
    @Test fun preservesEpisodeMembershipForMainAndExtraSections() {
        val sections = BangumiApi.parseSections("""
            {"code":0,"result":{
              "main_section":{"episodes":[
                {"id":1,"title":"1","long_title":"免费试看","badge":"","status":2},
                {"id":2,"title":"2","long_title":"会员正片","badge":"会员","status":13}
              ]},
              "section":[{"id":3,"title":"特别篇","episodes":[
                {"id":4,"title":"全片","badge":"大会员","status":13},
                {"id":5,"title":"预告","badge":"预告","status":2}
              ]}]
            }}
        """.trimIndent())

        assertEquals(2, sections.size)
        assertFalse(sections[0].episodes[0].isVipExclusive)
        assertTrue(sections[0].episodes[1].isVipExclusive)
        assertEquals("会员正片", sections[0].episodes[1].title_long)
        assertTrue(sections[1].episodes[0].isVipExclusive)
        assertFalse(sections[1].episodes[1].isVipExclusive)
    }

    @Test fun identifiesMembershipFromEpisodeBadgeWithoutMislabelingOtherAccessTypes() {
        for (badge in listOf("会员", "大会员", "大会员专享")) {
            assertTrue(badge, Bangumi.Episode(badge = badge).isVipExclusive)
        }
        for (badge in listOf("", "限免", "独家", "付费", "预告")) {
            assertFalse(badge, Bangumi.Episode(badge = badge).isVipExclusive)
        }
    }
}
