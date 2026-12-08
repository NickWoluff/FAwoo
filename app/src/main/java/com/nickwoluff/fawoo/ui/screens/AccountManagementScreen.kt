package com.nickwoluff.fawoo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.nickwoluff.fawoo.ui.components.FawTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.ui.components.FilledActionIconButton
import com.nickwoluff.fawoo.data.model.SessionState
import com.nickwoluff.fawoo.ui.components.LoginPrompt
import com.nickwoluff.fawoo.ui.components.OptionsAction
import com.nickwoluff.fawoo.ui.components.pageListPadding
import com.nickwoluff.fawoo.ui.components.pageWindowInsets

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AccountManagementScreen(
    session: SessionState,
    onOpenMenu: () -> Unit,
    onOptions: () -> Unit,
    onLogin: () -> Unit,
    onOpenAccountPage: (String) -> Unit,
) {
    Scaffold(contentWindowInsets = pageWindowInsets(), topBar = {
        FawTopAppBar(
            title = { Text(stringResource(R.string.account_manage)) },
            actions = { OptionsAction(onOptions) },
            navigationIcon = {
                FilledActionIconButton(onClick = onOpenMenu) {
                    Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.action_open_menu))
                }
            },
        )
    }) { padding ->
        if (session is SessionState.LoggedOut) {
            LoginPrompt(onLogin, Modifier.padding(padding))
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = pageListPadding(12.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                val sections = listOf(
                    Triple(R.string.account_info, Icons.Filled.AccountCircle, "/controls/settings/"),
                    Triple(R.string.account_profile, Icons.Filled.Edit, "/controls/profile/"),
                    Triple(R.string.account_content, Icons.Filled.Collections, "/controls/submissions/"),
                    Triple(R.string.account_security, Icons.Filled.Security, "/controls/settings/"),
                )
                sections.forEachIndexed { index, (label, icon, path) ->
                    item {
                        SegmentedListItem(
                            onClick = { onOpenAccountPage("https://www.furaffinity.net" + path) },
                            modifier = Modifier.fillMaxWidth(),
                            shapes = ListItemDefaults.segmentedShapes(index, sections.size),
                            leadingContent = { Icon(icon, contentDescription = null) },
                            supportingContent = if (label == R.string.account_security) {
                                { Text(stringResource(R.string.account_security_hint)) }
                            } else null,
                        ) { Text(stringResource(label)) }
                    }
                }
            }
        }
    }
}
