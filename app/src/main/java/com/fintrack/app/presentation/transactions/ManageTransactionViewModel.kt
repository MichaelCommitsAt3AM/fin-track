package com.fintrack.app.presentation.transactions

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fintrack.app.core.data.local.LocalAuthManager
import com.fintrack.app.core.domain.model.Currency
import com.fintrack.app.core.domain.model.TransactionType
import com.fintrack.app.core.domain.repository.CategoryRepository
import com.fintrack.app.core.domain.repository.ExternalTransactionRepository
import com.fintrack.app.core.domain.repository.TransactionRepository
import com.fintrack.app.presentation.settings.getIconByName
import com.fintrack.app.core.di.AppFlavorIntegration
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ManageTransactionViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val localAuthManager: LocalAuthManager,
    private val externalTransactionRepository: ExternalTransactionRepository,
    private val flavorIntegration: AppFlavorIntegration
) : ViewModel() {

    private val _transactionId = MutableStateFlow<String?>(null)

    val currencyPreference = localAuthManager.currencyPreference
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = Currency.KSH
        )

    private val _events = Channel<ManageTransactionEvent>()
    val events = _events.receiveAsFlow()

    // Get the transaction and map it to UI model
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val transaction: StateFlow<TransactionUiModel?> = _transactionId
        .filterNotNull()
        .flatMapLatest { id ->
            val externalFlow = if (flavorIntegration.supportsMpesa) {
                externalTransactionRepository.observeNewTransactions()
            } else {
                flowOf(emptyList())
            }

            combine(
                transactionRepository.getTransactionById(id),
                externalFlow,
                categoryRepository.getAllCategories()
            ) { localTxn, externalTxns, categories ->
                val transaction = localTxn ?: externalTxns.find { it.id == id }
                
                transaction?.let { txn ->
                    // Find category for icon and color
                    val category = categories.find { it.name == txn.category }
                    val icon = category?.iconName?.let { getIconByName(it) }
                        ?: getIconByName("wallet")
                    val color = try {
                        Color(android.graphics.Color.parseColor(category?.colorHex ?: "#CCCCCC"))
                    } catch (e: Exception) {
                        Color.Gray
                    }

                    // Convert to UI model
                    val displayAmount = if (txn.type == TransactionType.INCOME) {
                        txn.amount
                    } else {
                        -kotlin.math.abs(txn.amount)
                    }

                    TransactionUiModel(
                        id = txn.id,
                        amount = displayAmount,
                        category = txn.category,
                        dateMillis = txn.date,
                        description = com.fintrack.app.core.util.displayNotes(txn.notes),
                        paymentMethod = txn.paymentMethod,
                        transactionCost = if (flavorIntegration.supportsMpesa) txn.transactionCost else null,
                        icon = icon,
                        color = color
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun loadTransaction(id: String) {
        _transactionId.value = id
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            transactionRepository.deleteTransaction(id)
            _events.send(ManageTransactionEvent.NavigateBack)
        }
    }
}

data class TransactionUiModel(
    val id: String,
    val amount: Double,
    val category: String,
    val dateMillis: Long,
    val description: String?,
    val paymentMethod: String?,
    val transactionCost: Double?,
    val icon: ImageVector,
    val color: Color
)
