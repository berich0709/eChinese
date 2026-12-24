package com.echinese.core.data.mock

import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.ConsentRecord
import com.echinese.core.data.api.ConsentStatus
import com.echinese.core.data.api.DeviceSession
import com.echinese.core.data.api.LegalDocument
import com.echinese.core.data.api.LoginEvent
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/**
 * 演示模式下的账号安全状态（REQ-003 / 004 / 005）：
 * 提供合理的登录设备（标记当前设备 + 支持下线）、登录记录、条款同意与手机号账号持久化。
 * 由 [MockAuthApi] 持有，拆分至此以保持单个文件 ≤ 400 行。
 */
internal class MockAccountSecurityState(
    private val clock: Clock,
    private val db: EchineseDb?,
    private val initialConsentsAccepted: Boolean,
) {
    private val devicesByUser = mutableMapOf<String, MutableList<DeviceSession>>()
    private val historyByUser = mutableMapOf<String, MutableList<LoginEvent>>()
    private val consentsByUser = mutableMapOf<String, List<ConsentRecord>>()
    private val phoneAccounts = mutableMapOf<String, MockPhoneAccount>().apply {
        db?.kvQueries?.get(KEY_MOCK_PHONE_ACCOUNTS)?.executeAsOneOrNull()?.let { raw ->
            runCatching { EJson.decodeFromString(ListSerializer(MockPhoneAccount.serializer()), raw) }
                .getOrNull()
                ?.forEach { put(it.phoneNumber, it) }
        }
    }
    private val sentOtpPhones = mutableSetOf<String>()
    private var eventSeq = 0

    fun requireSignedIn(session: Session): Session {
        if (session.guest || session.accessToken.isNullOrBlank()) {
            throw AuthException(AuthError.Unauthenticated)
        }
        return session
    }

    fun recordLoginEvent(userId: String, signedIn: Boolean) {
        val list = historyFor(userId)
        list.add(
            0,
            LoginEvent(
                id = "evt-mock-${++eventSeq}",
                signedIn = signedIn,
                occurredAtMs = clock.nowMs(),
            ),
        )
    }

    fun listSessions(session: Session): List<DeviceSession> {
        val signedIn = requireSignedIn(session)
        return devicesFor(signedIn.userId).toList()
    }

    fun revokeSession(session: Session, sessionId: String) {
        val signedIn = requireSignedIn(session)
        val devices = devicesFor(signedIn.userId)
        val removed = devices.removeAll { it.id == sessionId }
        if (!removed) throw AuthException(AuthError.Server, code = CODE_SESSION_NOT_FOUND)
    }

    fun revokeOtherSessions(userId: String) {
        devicesFor(userId).removeAll { !it.current }
    }

    fun loginHistory(session: Session, limit: Int): List<LoginEvent> {
        val signedIn = requireSignedIn(session)
        return historyFor(signedIn.userId).take(limit.coerceIn(1, MAX_HISTORY))
    }

    fun consents(session: Session): ConsentStatus {
        val signedIn = requireSignedIn(session)
        val accepted = acceptedConsentsFor(signedIn.userId)
        val acceptedMap = accepted.associateBy { it.type }
        val upToDate = CURRENT_LEGAL_DOCS.all { doc -> acceptedMap[doc.type]?.version == doc.version }
        return ConsentStatus(
            current = CURRENT_LEGAL_DOCS,
            accepted = accepted,
            upToDate = upToDate,
        )
    }

    fun acceptConsents(session: Session, documents: List<LegalDocument>, locale: String): ConsentStatus {
        val signedIn = requireSignedIn(session)
        val expected = CURRENT_LEGAL_DOCS.associateBy { it.type }
        if (documents.size != expected.size || documents.map { it.type }.toSet() != expected.keys) {
            throw AuthException(AuthError.Server, code = CODE_CONSENT_MISMATCH)
        }
        for (doc in documents) {
            if (expected[doc.type]?.version != doc.version) {
                throw AuthException(AuthError.Server, code = CODE_CONSENT_MISMATCH)
            }
        }
        val normalizedLocale = locale.trim().takeIf { it.length in 2..35 } ?: "id"
        val now = clock.nowMs()
        val records = documents.sortedBy { it.type }.map {
            ConsentRecord(type = it.type, version = it.version, acceptedAtMs = now, locale = normalizedLocale)
        }
        consentsByUser[signedIn.userId] = records
        persistConsents(signedIn.userId, records)
        return ConsentStatus(current = CURRENT_LEGAL_DOCS, accepted = records, upToDate = true)
    }

    fun sendPhoneOtp(phoneNumber: String) {
        val trimmed = phoneNumber.trim()
        if (!E164_PATTERN.matches(trimmed)) {
            throw AuthException(AuthError.Server, code = CODE_INVALID_PHONE)
        }
        sentOtpPhones += trimmed
    }

    fun verifyPhoneOtp(phoneNumber: String, code: String, hash: (String) -> String): Session {
        val trimmed = phoneNumber.trim()
        if (!E164_PATTERN.matches(trimmed)) {
            throw AuthException(AuthError.Server, code = CODE_INVALID_PHONE)
        }
        if (code.trim() != DEMO_PHONE_OTP) {
            throw AuthException(AuthError.Server, code = CODE_INVALID_OTP)
        }
        sentOtpPhones.remove(trimmed)
        val existing = phoneAccounts[trimmed]
        val account = existing ?: MockPhoneAccount(
            phoneNumber = trimmed,
            userId = "u-phone-${trimmed.filter { it.isDigit() }}",
            name = "Learner ${trimmed.takeLast(4)}",
        ).also {
            phoneAccounts[trimmed] = it
            persistPhoneAccounts()
        }
        recordLoginEvent(account.userId, signedIn = true)
        return Session(
            userId = account.userId,
            displayName = account.name,
            accessToken = "mock-phone-${hash(trimmed)}",
            email = null,
        )
    }

    fun updatePhoneDisplayName(userId: String, name: String): Boolean {
        val entry = phoneAccounts.values.firstOrNull { it.userId == userId } ?: return false
        phoneAccounts[entry.phoneNumber] = entry.copy(name = name)
        persistPhoneAccounts()
        return true
    }

    fun phoneNumberFor(userId: String): String? =
        phoneAccounts.values.firstOrNull { it.userId == userId }?.phoneNumber

    fun removePhoneFor(userId: String): Boolean {
        val entry = phoneAccounts.values.firstOrNull { it.userId == userId } ?: return false
        phoneAccounts.remove(entry.phoneNumber)
        persistPhoneAccounts()
        return true
    }

    private fun devicesFor(userId: String): MutableList<DeviceSession> = devicesByUser.getOrPut(userId) {
        val now = clock.nowMs()
        mutableListOf(
            DeviceSession(
                id = "sess-current",
                createdAtMs = now - TWO_HOURS_MS,
                expiresAtMs = now + SEVEN_DAYS_MS,
                ipAddress = "114.122.10.*",
                userAgent = "eChinese Android (Current)",
                current = true,
            ),
            DeviceSession(
                id = "sess-web-demo",
                createdAtMs = now - ONE_DAY_MS,
                expiresAtMs = now + SIX_DAYS_MS,
                ipAddress = "103.47.132.*",
                userAgent = "Chrome / Web",
                current = false,
            ),
        )
    }

    private fun historyFor(userId: String): MutableList<LoginEvent> = historyByUser.getOrPut(userId) {
        val now = clock.nowMs()
        mutableListOf(
            LoginEvent(id = "evt-seed-1", signedIn = true, occurredAtMs = now - TWO_HOURS_MS),
            LoginEvent(id = "evt-seed-2", signedIn = false, occurredAtMs = now - ONE_DAY_MS),
            LoginEvent(id = "evt-seed-3", signedIn = true, occurredAtMs = now - TWO_DAYS_MS),
        )
    }

    private fun acceptedConsentsFor(userId: String): List<ConsentRecord> {
        consentsByUser[userId]?.let { return it }
        val stored = db?.kvQueries?.get(consentsKey(userId))?.executeAsOneOrNull()?.let { raw ->
            runCatching { EJson.decodeFromString(ListSerializer(StoredConsent.serializer()), raw) }.getOrNull()
        }
        val initial = when {
            stored != null -> stored.map { ConsentRecord(it.type, it.version, it.acceptedAtMs, it.locale) }
            initialConsentsAccepted -> CURRENT_LEGAL_DOCS.map {
                ConsentRecord(it.type, it.version, clock.nowMs() - ONE_DAY_MS, "id")
            }
            else -> emptyList()
        }
        consentsByUser[userId] = initial
        return initial
    }

    private fun persistConsents(userId: String, records: List<ConsentRecord>) {
        db?.kvQueries?.put(
            consentsKey(userId),
            EJson.encodeToString(
                ListSerializer(StoredConsent.serializer()),
                records.map { StoredConsent(it.type, it.version, it.acceptedAtMs, it.locale) },
            ),
        )
    }

    private fun persistPhoneAccounts() {
        db?.kvQueries?.put(
            KEY_MOCK_PHONE_ACCOUNTS,
            EJson.encodeToString(ListSerializer(MockPhoneAccount.serializer()), phoneAccounts.values.toList()),
        )
    }

    private fun consentsKey(userId: String): String = "$KEY_MOCK_CONSENTS_PREFIX$userId"

    @Serializable
    private data class MockPhoneAccount(
        val phoneNumber: String,
        val userId: String,
        val name: String,
    )

    @Serializable
    private data class StoredConsent(
        val type: String,
        val version: String,
        val acceptedAtMs: Long? = null,
        val locale: String = "id",
    )

    companion object {
        const val DEMO_PHONE_OTP = "123456"
        const val CODE_INVALID_PHONE = "INVALID_PHONE_NUMBER"
        const val CODE_INVALID_OTP = "INVALID_OTP"
        const val CODE_SESSION_NOT_FOUND = "session_not_found"
        const val CODE_CONSENT_MISMATCH = "consent_version_mismatch"

        val CURRENT_LEGAL_DOCS: List<LegalDocument> = listOf(
            LegalDocument(type = "terms", version = "v1", effectiveAt = "2026-11-11"),
            LegalDocument(type = "privacy", version = "v1", effectiveAt = "2026-11-11"),
        )

        private val E164_PATTERN = Regex("^\\+[1-9]\\d{6,14}$")
        private const val KEY_MOCK_PHONE_ACCOUNTS = "mock.auth.phones"
        private const val KEY_MOCK_CONSENTS_PREFIX = "mock.auth.consents."
        private const val MAX_HISTORY = 50
        private const val TWO_HOURS_MS = 2L * 60 * 60 * 1000
        private const val ONE_DAY_MS = 24L * 60 * 60 * 1000
        private const val TWO_DAYS_MS = 2L * ONE_DAY_MS
        private const val SIX_DAYS_MS = 6L * ONE_DAY_MS
        private const val SEVEN_DAYS_MS = 7L * ONE_DAY_MS
    }
}
