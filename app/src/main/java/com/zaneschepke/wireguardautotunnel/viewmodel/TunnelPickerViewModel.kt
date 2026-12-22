package com.zaneschepke.wireguardautotunnel.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelGroup
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelGroupRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.ui.state.tunnelsInListOrder
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TunnelPickerViewModel(
    private val tunnelRepository: TunnelRepository,
    groupRepository: TunnelGroupRepository,
) : ViewModel() {

    data class Data(val tunnels: List<TunnelConfig>, val groups: List<TunnelGroup>)

    val data: StateFlow<Data?> =
        combine(tunnelRepository.userTunnelsFlow, groupRepository.flow) { tunnels, groups ->
                Data(tunnelsInListOrder(groups, tunnels), groups)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setMobileDataTunnel(tunnel: TunnelConfig?) = viewModelScope.launch {
        tunnelRepository.updateMobileDataTunnel(tunnel)
    }

    fun setEthernetTunnel(tunnel: TunnelConfig?) = viewModelScope.launch {
        tunnelRepository.updateEthernetTunnel(tunnel)
    }
}
