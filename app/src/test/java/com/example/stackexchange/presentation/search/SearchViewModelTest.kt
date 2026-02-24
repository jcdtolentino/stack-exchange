package com.example.stackexchange.presentation.search

import com.example.stackexchange.data.api.StackExchangeApiService
import com.example.stackexchange.data.model.User
import com.example.stackexchange.data.model.UserResponse
import com.example.stackexchange.data.repository.UserRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val fakeUsers = listOf(
        User(
            userId = 1,
            displayName = "John Doe",
            reputation = 1000,
            profileImage = null,
            location = "New York",
            creationDate = 1_000_000L,
            link = null
        ),
        User(
            userId = 2,
            displayName = "Jane Smith",
            reputation = 2500,
            profileImage = null,
            location = "London",
            creationDate = 2_000_000L,
            link = null
        )
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createFakeApi(
        result: Response<UserResponse> = Response.success(
            UserResponse(items = fakeUsers, hasMore = false, quotaMax = 300, quotaRemaining = 299)
        )
    ): StackExchangeApiService {
        return object : StackExchangeApiService {
            override suspend fun searchUsers(
                name: String?,
                page: Int,
                site: String,
                sort: String,
                order: String,
                pageSize: Int
            ): Response<UserResponse> = result
        }
    }

    @Test
    fun `initial load populates users`() = runTest {
        val viewModel = SearchViewModel(UserRepository(createFakeApi()))

        val state = viewModel.state.value
        assertEquals(fakeUsers, state.users)
        assertFalse(state.isLoading)
        assertNull(state.error)
    }

    @Test
    fun `UpdateQuery intent updates query in state`() = runTest {
        val viewModel = SearchViewModel(UserRepository(createFakeApi()))

        viewModel.handleIntent(SearchIntent.UpdateQuery("kotlin"))

        assertEquals("kotlin", viewModel.state.value.query)
    }

    @Test
    fun `search with empty result shows error message`() = runTest {
        val emptyApi = createFakeApi(
            Response.success(
                UserResponse(items = emptyList(), hasMore = false, quotaMax = 300, quotaRemaining = 299)
            )
        )
        val viewModel = SearchViewModel(UserRepository(emptyApi))

        assertEquals("No users found", viewModel.state.value.error)
        assertTrue(viewModel.state.value.users.isEmpty())
    }

    @Test
    fun `api failure sets error state`() = runTest {
        val failingApi = object : StackExchangeApiService {
            override suspend fun searchUsers(
                name: String?,
                page: Int,
                site: String,
                sort: String,
                order: String,
                pageSize: Int
            ): Response<UserResponse> {
                throw RuntimeException("Network error")
            }
        }
        val viewModel = SearchViewModel(UserRepository(failingApi))

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertEquals("Network error", state.error)
    }

    @Test
    fun `load more appends users and increments page`() = runTest {
        val page2Users = listOf(
            User(
                userId = 3,
                displayName = "Bob Wilson",
                reputation = 500,
                profileImage = null,
                location = "Paris",
                creationDate = 3_000_000L,
                link = null
            )
        )

        var requestedPage = 1
        val pagedApi = object : StackExchangeApiService {
            override suspend fun searchUsers(
                name: String?,
                page: Int,
                site: String,
                sort: String,
                order: String,
                pageSize: Int
            ): Response<UserResponse> {
                requestedPage = page
                return if (page == 1) {
                    Response.success(
                        UserResponse(items = fakeUsers, hasMore = true, quotaMax = 300, quotaRemaining = 299)
                    )
                } else {
                    Response.success(
                        UserResponse(items = page2Users, hasMore = false, quotaMax = 300, quotaRemaining = 298)
                    )
                }
            }
        }

        val viewModel = SearchViewModel(UserRepository(pagedApi))

        // Initial load should have hasMore = true
        assertTrue(viewModel.state.value.hasMore)
        assertEquals(1, viewModel.state.value.currentPage)

        // Trigger load more
        viewModel.handleIntent(SearchIntent.LoadMore)

        val state = viewModel.state.value
        assertEquals(fakeUsers + page2Users, state.users)
        assertEquals(2, state.currentPage)
        assertFalse(state.hasMore)
        assertFalse(state.isLoadingMore)
        assertEquals(2, requestedPage)
    }

    @Test
    fun `load more does nothing when hasMore is false`() = runTest {
        val api = createFakeApi(
            Response.success(
                UserResponse(items = fakeUsers, hasMore = false, quotaMax = 300, quotaRemaining = 299)
            )
        )
        val viewModel = SearchViewModel(UserRepository(api))

        viewModel.handleIntent(SearchIntent.LoadMore)

        // Should still be on page 1 with original users
        assertEquals(1, viewModel.state.value.currentPage)
        assertEquals(fakeUsers, viewModel.state.value.users)
    }
}
