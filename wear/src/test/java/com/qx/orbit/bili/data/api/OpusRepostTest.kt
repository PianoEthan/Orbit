package com.qx.orbit.bili.data.api

import com.google.gson.JsonParser
import com.qx.orbit.bili.data.model.Opus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpusRepostTest {
    @Test
    fun parsesSourceDynamicIdAndForwardPermissionFromOpus() {
        val item = OpusApi.OpusRawItem(
            id_str = "1066408876054675478",
            type = Opus.TYPE_DYNAMIC,
            modules = JsonParser.parseString(
                """[{"module_type":"MODULE_TYPE_STAT","module_stat":{"forward":{"count":7,"forbidden":true}}}]"""
            ),
            basic = DynamicApi.BasicData(comment_id_str = "456")
        )
        val opus = OpusApi.parseOpusFromHtml(item, id = 123)

        assertEquals(1066408876054675478L, opus.id)
        val stats = requireNotNull(opus.stats)
        assertEquals(7, stats.share)
        assertTrue(stats.share_disabled)
    }
}
