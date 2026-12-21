package com.fsck.k9.activity.compose

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.fsck.k9.activity.compose.RecipientPresenter.CryptoMode
import org.junit.Test
import org.openintents.openpgp.OpenPgpApiManager.OpenPgpProviderState

class ComposeCryptoStatusTest {

    @Test
    fun `sign by default should sign when the message is not encrypted`() {
        // Arrange
        val testSubject = createStatus(isSignByDefault = true)

        // Act + Assert
        assertThat(testSubject.isSignOnly).isTrue()
        assertThat(testSubject.isSigningEnabled()).isTrue()
        assertThat(testSubject.isEncryptionEnabled).isFalse()
    }

    @Test
    fun `sign by default should keep encrypting replies to encrypted mail`() {
        // Arrange
        val testSubject = createStatus(isSignByDefault = true, isReplyToEncrypted = true)

        // Act + Assert
        assertThat(testSubject.isEncryptionEnabled).isTrue()
        assertThat(testSubject.isSignOnly).isFalse()
        assertThat(testSubject.isSigningEnabled()).isTrue()
    }

    @Test
    fun `sign by default should do nothing without a crypto provider`() {
        // Arrange
        val testSubject = createStatus(
            isSignByDefault = true,
            openPgpProviderState = OpenPgpProviderState.UNCONFIGURED,
        )

        // Act + Assert
        assertThat(testSubject.isSignOnly).isFalse()
        assertThat(testSubject.isSigningEnabled()).isFalse()
    }

    @Test
    fun `without sign by default should not sign`() {
        // Arrange
        val testSubject = createStatus(isSignByDefault = false)

        // Act + Assert
        assertThat(testSubject.isSigningEnabled()).isFalse()
    }

    @Test
    fun `withPgpInlineDisabled should turn off inline and keep signing`() {
        // Arrange
        val testSubject = createStatus(isSignByDefault = true, isPgpInlineModeEnabled = true)

        // Act
        val result = testSubject.withPgpInlineDisabled()

        // Assert
        assertThat(result.isPgpInlineModeEnabled).isFalse()
        assertThat(result.attachErrorStateOrNull).isNull()
        assertThat(result.isSignOnly).isTrue()
    }

    private fun createStatus(
        isSignByDefault: Boolean,
        isReplyToEncrypted: Boolean = false,
        isPgpInlineModeEnabled: Boolean = false,
        openPgpProviderState: OpenPgpProviderState = OpenPgpProviderState.OK,
    ) = ComposeCryptoStatus(
        openPgpProviderState = openPgpProviderState,
        openPgpKeyId = 123L,
        recipientAddresses = listOf("to@domain.example"),
        isPgpInlineModeEnabled = isPgpInlineModeEnabled,
        isSenderPreferEncryptMutual = false,
        isReplyToEncrypted = isReplyToEncrypted,
        isEncryptAllDrafts = false,
        isEncryptSubject = false,
        cryptoMode = CryptoMode.NO_CHOICE,
        isSignByDefault = isSignByDefault,
    )
}
