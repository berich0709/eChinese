package com.echinese.feature.commerce.unlock

import com.echinese.core.data.api.EntitlementRepository
import com.echinese.core.data.api.RedeemResult
import com.echinese.core.model.commerce.Offer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 解锁面板的界面状态（不可变）。[offer] 为 null 表示还在加载或没有对应 offer；
 * [errorKey] 是文案表里的键（兑换失败时由仓库返回），[success] 为 true 时面板显示成功提示再关闭。
 */
data class UnlockUiState(
    val offer: Offer? = null,
    val code: String = "",
    val errorKey: String? = null,
    val success: Boolean = false,
    val busy: Boolean = false,
) {
    /** 输入为空、正在请求或已成功时都不能再点「激活」。 */
    val canActivate: Boolean get() = code.isNotBlank() && !busy && !success
}

/**
 * 解锁面板模型：取 offer、接收兑换码、调用仓库兑换。界面只读 [state]，事件通过方法往上送；
 * 兑换成功不在这里导航（由 [UnlockEntry] 在显示成功提示后调 nav.back()）。
 */
class UnlockModel(
    private val entitlements: EntitlementRepository,
    private val offerIds: List<String>,
) {
    private val _state = MutableStateFlow(UnlockUiState())
    val state: StateFlow<UnlockUiState> = _state.asStateFlow()

    /** 面板打开时取一次 offer；多个 offer 只展示第一个（其余以后再做）。读取失败时保持默认标题。 */
    suspend fun load() {
        val offers = try {
            entitlements.offers(offerIds)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        _state.update { it.copy(offer = offers.firstOrNull()) }
    }

    /** 输入变化时清掉上一次的失败提示，错误红框随之消失。 */
    fun onCodeChange(code: String) {
        _state.update { it.copy(code = code, errorKey = null) }
    }

    /** 兑换：成功返回 true；失败把仓库返回的 messageKey 写进状态并返回 false。 */
    suspend fun activate(): Boolean {
        val current = _state.value
        if (!current.canActivate) return false
        _state.update { it.copy(busy = true, errorKey = null) }
        val result = try {
            entitlements.redeem(current.code.trim())
        } catch (e: CancellationException) {
            _state.update { it.copy(busy = false) }
            throw e
        } catch (_: Exception) {
            null
        }
        return when (result) {
            is RedeemResult.Success -> {
                _state.update { it.copy(busy = false, success = true, errorKey = null) }
                true
            }

            is RedeemResult.Failed -> {
                _state.update { it.copy(busy = false, errorKey = result.messageKey) }
                false
            }

            null -> {
                _state.update { it.copy(busy = false, errorKey = "commerce.redeem_failed") }
                false
            }
        }
    }
}
