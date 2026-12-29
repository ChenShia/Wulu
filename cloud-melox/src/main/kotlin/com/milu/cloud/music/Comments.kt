package com.milu.cloud.music

import com.milu.cloud.api.CloudComment
import com.milu.cloud.api.CloudCommentOrder
import com.milu.cloud.api.CloudCommentPage
import com.milu.cloud.api.CloudCommentRepository
import com.milu.cloud.api.CloudReplyPage
import org.json.JSONArray
import org.json.JSONObject

/** NetEase song/album comments: public plain feed for reading, weapi for like/post. */
internal class Comments(
    private val sessions: Sessions,
    private val transport: Transport,
) : CloudCommentRepository {
    private suspend fun currentCookie(): String = sessions.cookie(sessions.state.value.revision)

    override suspend fun list(
        threadId: String,
        order: CloudCommentOrder,
        offset: Int,
        limit: Int,
    ): CloudCommentPage {
        val sortType = when (order) {
            CloudCommentOrder.Recommend -> 1
            CloudCommentOrder.Hot -> 2
            CloudCommentOrder.Latest -> 3
        }
        val body = transport.commentFeed(threadId, sortType, -1L, offset, limit, currentCookie())
        val data = body.optJSONObject("data") ?: body
        val total = data.optInt("totalCount", data.optInt("total", 0))
        val more = data.optBoolean("hasMore", data.optBoolean("more", false))
        val hot = data.optJSONArray("hotComments").orEmpty()
        val top = data.optJSONArray("topComments").orEmpty()
        val latest = data.optJSONArray("comments").orEmpty()
        return when (order) {
            CloudCommentOrder.Recommend -> {
                val seen = HashSet<Long>()
                val merged = ArrayList<CloudComment>()
                for (item in top) {
                    val comment = parse(item, isHot = true)
                    if (seen.add(comment.id)) merged += comment
                }
                for (item in hot) {
                    val comment = parse(item, isHot = true)
                    if (seen.add(comment.id)) merged += comment
                }
                for (item in latest) {
                    val comment = parse(item, isHot = false)
                    if (seen.add(comment.id)) merged += comment
                }
                CloudCommentPage(
                    comments = merged,
                    total = total,
                    nextOffset = if (more) offset + latest.size.coerceAtLeast(1) else null,
                )
            }
            CloudCommentOrder.Hot -> CloudCommentPage(
                comments = (hot.ifEmpty { latest }).map { parse(it, isHot = true) },
                total = total,
                nextOffset = null,
            )
            CloudCommentOrder.Latest -> CloudCommentPage(
                comments = latest.map { parse(it, isHot = false) },
                total = total,
                nextOffset = if (more && latest.size > 0) offset + latest.size else null,
            )
        }
    }

    override suspend fun replies(
        threadId: String,
        parentCommentId: Long,
        time: Long,
        limit: Int,
    ): CloudReplyPage {
        val params = mapOf(
            "threadId" to threadId,
            "parentCommentId" to parentCommentId.toString(),
            "time" to time.toString(),
            "limit" to limit.toString(),
        )
        val body = transport.post("/api/resource/comment/floor/get", params, currentCookie()).body.checked()
        val data = body.optJSONObject("data") ?: body
        val comments = data.optJSONArray("comments").orEmpty().map { parse(it, isHot = false) }
        val hasMore = data.optBoolean("hasMore", false) && comments.isNotEmpty()
        val nextTime = if (!hasMore) null else {
            data.optLong("time", -1L).takeIf { it > 0L }
                ?: comments.lastOrNull()?.timeMs?.takeIf { it > 0L }
        }
        return CloudReplyPage(
            comments = comments,
            total = data.optInt("totalCount", data.optInt("total", 0)),
            nextTime = nextTime,
        )
    }

    override suspend fun like(threadId: String, commentId: Long, liked: Boolean) {
        val cookie = currentCookie()
        val params = mapOf(
            "threadId" to threadId,
            "commentId" to commentId.toString(),
        )
        val path = if (liked) "/api/v1/comment/like" else "/api/v1/comment/unlike"
        transport.post(path, params, cookie).body.checked()
    }

    override suspend fun post(threadId: String, content: String, replyToCommentId: Long?) {
        val cookie = currentCookie()
        val params = mapOf(
            "threadId" to threadId,
            "content" to content,
            "commentId" to (replyToCommentId?.toString().orEmpty()),
        )
        transport.post("/api/comment/post", params, cookie).body.checked()
    }

    private fun parse(item: JSONObject, isHot: Boolean): CloudComment {
        val user = item.optJSONObject("user")
        val floor = item.optJSONObject("showFloorComment")
        val replies = item.optJSONArray("beReplied").orEmpty()
        val preview = replies.firstOrNull()?.let { reply ->
            val replyUser = reply.optJSONObject("user")?.optString("nickname").orEmpty()
            val replyContent = reply.optString("content").orEmpty()
            if (replyContent.isNotBlank()) {
                if (replyUser.isNotBlank()) "@$replyUser：$replyContent" else replyContent
            } else null
        }
        val rawIp = (item.optJSONObject("ipLocation")?.optString("ip")
            ?: item.optString("ipLocation")).orEmpty()
        val ip = rawIp.takeIf {
            it.isNotBlank() && it.lowercase() !in setOf("null", "none", "unknown", "null ")
        }?.trim()
        return CloudComment(
            id = item.optLong("commentId"),
            content = item.optString("content").orEmpty(),
            nickname = user?.optString("nickname").orEmpty().ifBlank { "网易云音乐用户" },
            avatarUrl = user?.optString("avatarUrl")?.replace("http://", "https://"),
            timeMs = item.optLong("time"),
            ipLocation = ip?.takeIf { it.isNotBlank() },
            liked = item.optBoolean("liked", false),
            likedCount = item.optInt("likedCount", 0),
            replyCount = when {
                floor?.has("replyCount") == true -> floor.optInt("replyCount")
                item.has("replyCount") -> item.optInt("replyCount")
                else -> replies.size
            },
            isHot = isHot,
            replyPreview = preview,
        )
    }
}

private fun JSONArray?.orEmpty(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
