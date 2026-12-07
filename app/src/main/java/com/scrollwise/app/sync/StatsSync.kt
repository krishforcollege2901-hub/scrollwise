package com.scrollwise.app.sync

/** Privacy-first aggregate shape. No accessibility text or raw UI hierarchy belongs here. */
data class AppSplitPayload(val date:String,val appPackage:String,val reelCount:Int,val viewDurationMs:Long)

interface StatsSyncBackend {
    suspend fun upload(rows: List<AppSplitPayload>): Boolean
}

class NoOpStatsSyncBackend : StatsSyncBackend {
    override suspend fun upload(rows: List<AppSplitPayload>) = true
}
