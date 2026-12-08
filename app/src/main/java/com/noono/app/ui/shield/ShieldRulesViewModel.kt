package com.noono.app.ui.shield

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.blocker.AccessAttemptEntity
import com.noono.app.data.blocker.BlockRuleEntity
import com.noono.app.data.blocker.BlockerDao
import com.noono.app.vpn.VpnController
import com.noono.app.vpn.blacklist.BlockerBlacklist
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Длительность временного обхода из лога попыток. */
const val BYPASS_MILLIS: Long = 10L * 60 * 1000 // 10 минут

data class ShieldRulesUiState(
    val userRules: List<BlockRuleEntity> = emptyList(),
    val attempts: List<AccessAttemptEntity> = emptyList(),
    /** Счётчик для перерисовки обходов по таймеру. */
    val now: Long = System.currentTimeMillis(),
    /** Сетевое обновление: идёт ли загрузка и последнее сообщение. */
    val updating: Boolean = false,
    val updateMessage: String? = null,
    /** Метаданные последнего обновления: (время, число правил) или null. */
    val lastUpdateAt: Long = 0L,
    val lastUpdateCount: Int = 0,
)

/**
 * ViewModel экрана «Правила и попытки»:
 *  - CRUD пользовательских правил (source=USER), после каждой мутации —
 *    перезагрузка блэклиста (работает и при поднятом щите);
 *  - лог последних попыток пробить щит;
 *  - временный обход домена на 10 минут (in-memory, не переживает перезапуск —
 *    осознанно: обход короткий, а не постоянное послабление).
 */
@HiltViewModel
class ShieldRulesViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val blockerDao: BlockerDao,
    private val vpnController: VpnController,
    private val blacklist: BlockerBlacklist,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ShieldRulesUiState())
    val uiState: StateFlow<ShieldRulesUiState> = _uiState.asStateFlow()

    /** Ошибка валидации домена (null = всё ок). */
    private val _addError = MutableStateFlow<String?>(null)
    val addError: StateFlow<String?> = _addError.asStateFlow()

    init {
        viewModelScope.launch {
            blockerDao.observeUserRules().collect { rules ->
                _uiState.value = _uiState.value.copy(userRules = rules)
            }
        }
        viewModelScope.launch {
            blockerDao.observeRecent(100).collect { attempts ->
                _uiState.value = _uiState.value.copy(attempts = attempts)
            }
        }
        // Тик раз в 30 сек — чтобы «обход до HH:mm» сам исчезал по истечении.
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(30_000)
                _uiState.value = _uiState.value.copy(now = System.currentTimeMillis())
            }
        }
        // Метаданные последнего сетевого обновления (для карточки обновления).
        viewModelScope.launch {
            val last = com.noono.app.system.blockerupdate.BlacklistUpdateStore.lastUpdate(context)
            if (last != null) {
                _uiState.value = _uiState.value.copy(
                    lastUpdateAt = last.first,
                    lastUpdateCount = last.second,
                )
            }
        }
    }

    private val domainRegex = Regex("""^[a-z0-9]([a-z0-9.-]*[a-z0-9])?\.[a-z]{2,}$""")

    /**
     * Сетевое обновление блэклиста (one-shot, после подтверждения в UI).
     * БД обновляется атомарно: полная загрузка+парсинг → replace REMOTE-пачки.
     */
    fun updateFromNetwork() {
        if (_uiState.value.updating) return
        _uiState.value = _uiState.value.copy(updating = true, updateMessage = null)
        viewModelScope.launch {
            runCatching {
                val rules = com.noono.app.system.blockerupdate.BlacklistUpdater.download(
                    com.noono.app.system.blockerupdate.BlacklistUpdater.DEFAULT_URL,
                )
                // Полная замена удалённой пачки: старая сеть не копится.
                blockerDao.deleteBySource(BlockRuleEntity.Source.REMOTE)
                blockerDao.insertRules(rules)
                vpnController.refreshBlacklist()
                com.noono.app.system.blockerupdate.BlacklistUpdateStore.record(context, rules.size)
                _uiState.value = _uiState.value.copy(
                    updating = false,
                    updateMessage = "Список обновлён: ${rules.size} доменов.",
                    lastUpdateAt = System.currentTimeMillis(),
                    lastUpdateCount = rules.size,
                )
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(
                    updating = false,
                    updateMessage = "Не удалось обновить: ${e.message ?: "ошибка сети"}",
                )
            }
        }
    }

    /**
     * Добавить правило. Домен нормализуется (lowercase, без "*." и точки в
     * конце), валидируется строго — в блэклист не попадает мусор.
     */
    fun addRule(rawDomain: String, includeSubdomains: Boolean) {
        val normalized = rawDomain.trim().lowercase()
            .removePrefix("*.").removePrefix("http://").removePrefix("https://")
            .trimEnd('/').trimEnd('.')
        if (!domainRegex.matches(normalized) || normalized.length > 100) {
            _addError.value = "Не похоже на домен. Пример: example.com"
            return
        }
        _addError.value = null
        viewModelScope.launch {
            blockerDao.insertRule(
                BlockRuleEntity(
                    domain = if (includeSubdomains) "*.$normalized" else normalized,
                    kind = if (includeSubdomains) BlockRuleEntity.Kind.WILDCARD else BlockRuleEntity.Kind.EXACT,
                    source = BlockRuleEntity.Source.USER,
                    createdAt = System.currentTimeMillis(),
                )
            )
            vpnController.refreshBlacklist()
        }
    }

    fun deleteRule(rule: BlockRuleEntity) {
        viewModelScope.launch {
            blockerDao.deleteRule(rule)
            vpnController.refreshBlacklist()
        }
    }

    /** Временный обход домена на 10 минут (поддомены тоже открываются). */
    fun bypassFor(domain: String) {
        val base = domain.trim().lowercase().trimEnd('.')
        if (base.isEmpty()) return
        blacklist.allowTemporarily(base, System.currentTimeMillis() + BYPASS_MILLIS)
        _uiState.value = _uiState.value.copy(now = System.currentTimeMillis())
    }

    /** Активен ли временный обход домена прямо сейчас. */
    fun isBypassed(domain: String): Boolean =
        blacklist.isTemporarilyAllowed(domain.trim().lowercase().trimEnd('.'))
}
