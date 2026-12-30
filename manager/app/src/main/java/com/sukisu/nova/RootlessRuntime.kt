package com.sukisu.nova

import android.content.Context
import com.sukisu.nova.data.dirtyfrag.DirtyFragRepository
import com.sukisu.nova.data.ghostlock.AndroidGhostlockRepository
import com.sukisu.nova.data.ghostlock.AssetConfigLoader
import com.sukisu.nova.data.ghostlock.BuiltinProfileCatalog
import com.sukisu.nova.data.ghostlock.UserProfileStore
import com.sukisu.nova.data.dirtywrap.DirtyWrapRepository
import com.sukisu.nova.data.shizuku.ShizukuExploitRunner

object RootlessRuntime {
    lateinit var shizukuRunner: ShizukuExploitRunner
        private set
    lateinit var ghostlockRepository: AndroidGhostlockRepository
        private set
    lateinit var dirtyFragRepository: DirtyFragRepository
        private set
    lateinit var dirtyWrapRepository: DirtyWrapRepository
        private set

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val app = context.applicationContext
            shizukuRunner = ShizukuExploitRunner(app)
            shizukuRunner.init()
            val assetLoader = AssetConfigLoader(app)
            val catalog = BuiltinProfileCatalog(assetLoader)
            val userStore = UserProfileStore(app, assetLoader)
            ghostlockRepository = AndroidGhostlockRepository(
                context = app,
                catalog = catalog,
                userStore = userStore,
                shizukuRunner = shizukuRunner,
                assetLoader = assetLoader,
            )
            dirtyFragRepository = DirtyFragRepository(app)
            dirtyWrapRepository = DirtyWrapRepository(app, shizukuRunner)
            initialized = true
        }
    }
}
