package com.shadow.firetv

import app.cash.turbine.test
import com.shadow.firetv.core.data.MovieRepository
import com.shadow.firetv.core.model.AppVersionResponse
import com.shadow.firetv.core.model.MainAppVersion
import com.shadow.firetv.feature.update.UpdateEvent
import com.shadow.firetv.feature.update.UpdateViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val repository: MovieRepository = mockk(relaxed = true)

    private fun apkFile() = File(tempFolder.root, "update.apk")

    private fun serverVersion(code: Int, downloadUrl: String? = "/app/download/main") {
        coEvery { repository.getAppVersion() } returns Result.success(
            AppVersionResponse(MainAppVersion(versionCode = code, versionName = "1.0.$code", changelog = "Neu", downloadUrl = downloadUrl))
        )
    }

    private fun downloadSucceeds() {
        coEvery { repository.downloadFile(any(), any(), any()) } answers {
            val target = secondArg<File>()
            target.writeText("apk")
            thirdArg<(Int) -> Unit>().invoke(100)
            Result.success(target)
        }
    }

    private fun viewModel() = UpdateViewModel(repository, installedVersionCode = 10, apkFile = apkFile())

    @Test
    fun `newer server version is offered as update`() {
        serverVersion(12)
        val viewModel = viewModel()

        viewModel.checkForUpdate()

        assertEquals(12, viewModel.uiState.value.available?.versionCode)
    }

    @Test
    fun `same or older server version is not offered and removes old download`() {
        apkFile().writeText("alt")
        serverVersion(10)
        val viewModel = viewModel()

        viewModel.checkForUpdate()

        assertNull(viewModel.uiState.value.available)
        assertFalse(apkFile().exists())
    }

    @Test
    fun `forced check offers a previously dismissed version again`() {
        serverVersion(12)
        val viewModel = viewModel()
        viewModel.checkForUpdate()
        viewModel.dismissUpdate()

        viewModel.checkForUpdate()
        assertEquals(null, viewModel.uiState.value.available)

        viewModel.checkForUpdate(force = true)
        assertEquals(12, viewModel.uiState.value.available?.versionCode)
    }

    @Test
    fun `dismissed version is not offered again but a newer one is`() {
        serverVersion(12)
        val viewModel = viewModel()
        viewModel.checkForUpdate()
        viewModel.dismissUpdate()

        viewModel.checkForUpdate()
        assertNull(viewModel.uiState.value.available)

        serverVersion(13)
        viewModel.checkForUpdate()
        assertEquals(13, viewModel.uiState.value.available?.versionCode)
    }

    @Test
    fun `network error offers no update`() {
        coEvery { repository.getAppVersion() } returns Result.failure(Exception("offline"))
        val viewModel = viewModel()

        viewModel.checkForUpdate()

        assertNull(viewModel.uiState.value.available)
    }

    @Test
    fun `start update downloads apk relative to backend and requests installation`() = runTest {
        serverVersion(12)
        downloadSucceeds()
        val viewModel = viewModel()
        viewModel.checkForUpdate()

        viewModel.events.test {
            viewModel.startUpdate()
            assertEquals(UpdateEvent.Install(apkFile()), awaitItem())
        }
        coVerify { repository.downloadFile("app/download/main", apkFile(), any()) }
        assertFalse(viewModel.uiState.value.isDownloading)
        assertEquals(100, viewModel.uiState.value.progress)
    }

    @Test
    fun `second install attempt reuses downloaded apk`() = runTest {
        serverVersion(12)
        downloadSucceeds()
        val viewModel = viewModel()
        viewModel.checkForUpdate()

        viewModel.events.test {
            viewModel.startUpdate()
            awaitItem()
            viewModel.startUpdate()
            assertEquals(UpdateEvent.Install(apkFile()), awaitItem())
        }
        coVerify(exactly = 1) { repository.downloadFile(any(), any(), any()) }
    }

    @Test
    fun `failed download shows error and keeps update offered`() {
        serverVersion(12)
        coEvery { repository.downloadFile(any(), any(), any()) } returns Result.failure(Exception("HTTP 404"))
        val viewModel = viewModel()
        viewModel.checkForUpdate()

        viewModel.startUpdate()

        val state = viewModel.uiState.value
        assertEquals("HTTP 404", state.error)
        assertFalse(state.isDownloading)
        assertEquals(12, state.available?.versionCode)
    }

    @Test
    fun `failed installation discards apk and downloads again`() = runTest {
        serverVersion(12)
        downloadSucceeds()
        val viewModel = viewModel()
        viewModel.checkForUpdate()

        viewModel.events.test {
            viewModel.startUpdate()
            awaitItem()
            viewModel.onInstallFailed("beschädigt")
            assertFalse(apkFile().exists())
            viewModel.startUpdate()
            awaitItem()
        }
        coVerify(exactly = 2) { repository.downloadFile(any(), any(), any()) }
    }
}
