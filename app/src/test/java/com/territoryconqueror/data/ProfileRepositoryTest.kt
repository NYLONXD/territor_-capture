package com.territoryconqueror.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.territoryconqueror.store.StoreCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The real repository, saving to a temporary file instead of the phone's storage. */
class ProfileRepositoryTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val repository by lazy {
        val store = PreferenceDataStoreFactory.create(scope = scope) { File(temp.root, "profile.preferences_pb") }
        ProfileRepository(store, scope)
    }

    private val candy = StoreCatalog.forTheme("candy")!! // 400 coins
    private val forest = StoreCatalog.forTheme("forest")!! // 400 coins

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `rewards are added to the starter coins`() = runBlocking {
        val after = repository.award(50)
        assertEquals(PlayerProfile.STARTER_COINS + 50, after.coins)
        assertEquals(50, after.lifetimeCoins)
    }

    @Test
    fun `a purchase is saved and can't be repeated`() = runBlocking {
        repository.award(400) // 100 starter + 400 = 500
        val first = repository.purchase(candy)
        first as PurchaseResult.Purchased
        assertEquals(100, first.profile.coins)
        assertSame(PurchaseResult.AlreadyOwned, repository.purchase(candy))
    }

    @Test
    fun `two purchases at the same moment can't spend the same coins twice`() = runBlocking {
        repository.award(300) // 400 coins: enough for one of the two themes, not both
        val results = listOf(
            async { repository.purchase(candy) },
            async { repository.purchase(forest) },
        ).awaitAll()
        assertEquals(1, results.count { it is PurchaseResult.Purchased })
        assertTrue(results.any { it is PurchaseResult.NotEnoughCoins })
        assertEquals(0, repository.award(0).coins)
    }
}
