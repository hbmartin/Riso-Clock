package me.haroldmartin.risoclock.look

import me.haroldmartin.riso.RisoPaging
import java.time.ZonedDateTime

/** What most pages need: the present minute, the way to write it and the way to turn pages. */
internal data class PageContext(val now: ZonedDateTime, val text: TimeText, val paging: RisoPaging = RisoPaging())
