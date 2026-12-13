package dev.vtoppp.vtop.ui.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vtoppp.vtop.ui.theme.AppChip
import dev.vtoppp.vtop.R
import dev.vtoppp.vtop.data.GitHubCommunityClient
import dev.vtoppp.vtop.data.GitHubContributor
import dev.vtoppp.vtop.data.GitHubIssue
import dev.vtoppp.vtop.ui.theme.AppDimens
import dev.vtoppp.vtop.ui.theme.AppModalBottomSheet

private const val GITHUB_REPO_URL = "https://github.com/vtop-xceed/vtop-android"
private const val GITHUB_ISSUES_URL = "https://github.com/vtop-xceed/vtop-android/issues"

/**
 * Lazy bottom sheet displaying open GitHub issues so users can see how to contribute.
 * Data is only fetched when the sheet is displayed.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ContributeSheet(
    onDismiss: () -> Unit,
) {
    CommunitySheetScaffold(
        onDismiss = onDismiss,
        iconRes = R.drawable.ic_code,
        title = "Contribute to VTOP",
        subtitle = "Open issues & ways to get involved",
        appreciationText = "Any and all help is very much appreciated! Whether it's reporting bugs, suggesting improvements, fixing issues, or contributing code to the project.",
        appreciationContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
        appreciationContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        loadingText = "Fetching open GitHub issues\u2026",
        errorText = "Could not fetch issues right now.",
        errorButtonText = "Open Issues on GitHub",
        githubUrl = GITHUB_ISSUES_URL,
        emptyText = "No open issues found right now!\nFeel free to open a new one on GitHub.",
        listHeight = 280.dp,
        fetch = { GitHubCommunityClient.fetchOpenIssues() },
        itemKey = { it.id },
        itemUrl = { it.htmlUrl },
        listHeading = { count -> "Open Issues ($count)" },
    ) { issue, onClick ->
        IssueRow(issue = issue, onClick = onClick)
    }
}

@Composable
private fun IssueRow(issue: GitHubIssue, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(AppDimens.CompactPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "#${issue.number}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "by ${issue.author}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = issue.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (issue.labels.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    issue.labels.take(3).forEach { label ->
                        AppChip(
                            text = label,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = null,
                            fontWeight = FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Lazy bottom sheet displaying project contributors and community tribute.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ContributorsSheet(
    onDismiss: () -> Unit,
) {
    CommunitySheetScaffold(
        onDismiss = onDismiss,
        iconRes = R.drawable.ic_group,
        title = "Project Contributors",
        subtitle = "The people building VTOP for students",
        appreciationText = "A sincere tribute and thank you to every contributor who helps build, test, and improve this open-source application!",
        appreciationContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
        appreciationContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        loadingText = "Loading contributors\u2026",
        errorText = "Could not load contributors right now.",
        errorButtonText = "Open Repository",
        githubUrl = GITHUB_REPO_URL,
        emptyText = "No contributors found.",
        listHeight = 260.dp,
        fetch = { GitHubCommunityClient.fetchContributors() },
        itemKey = { it.id },
        itemUrl = { it.htmlUrl },
    ) { contributor, onClick ->
        ContributorRow(contributor = contributor, onClick = onClick)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> CommunitySheetScaffold(
    onDismiss: () -> Unit,
    iconRes: Int,
    title: String,
    subtitle: String,
    appreciationText: String,
    appreciationContainerColor: Color,
    appreciationContentColor: Color,
    loadingText: String,
    errorText: String,
    errorButtonText: String,
    githubUrl: String,
    emptyText: String,
    listHeight: Dp,
    fetch: suspend () -> Result<List<T>>,
    itemKey: (T) -> Any,
    itemUrl: (T) -> String,
    listHeading: ((Int) -> String)? = null,
    itemContent: @Composable (T, () -> Unit) -> Unit,
) {
    val context = LocalContext.current

    var items by remember { mutableStateOf<List<T>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    // Lazy network fetch on user action only; keys stay Unit so a recreated fetch lambda never restarts it
    LaunchedEffect(Unit) {
        fetch().fold(
            onSuccess = {
                items = it
                loading = false
            },
            onFailure = {
                error = it.message ?: "Failed to load"
                loading = false
            },
        )
    }

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        CommunitySheetHeader(
            iconRes = iconRes,
            title = title,
            subtitle = subtitle,
        )

        Spacer(Modifier.height(AppDimens.ItemGap))

        // Appreciation Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = appreciationContainerColor,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = appreciationText,
                style = MaterialTheme.typography.bodyMedium,
                color = appreciationContentColor,
                modifier = Modifier.padding(AppDimens.CardPadding),
                lineHeight = 20.sp,
            )
        }

        Spacer(Modifier.height(AppDimens.CardPadding))

        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AppDimens.ItemGap),
                    ) {
                        LoadingIndicator(modifier = Modifier.size(36.dp))
                        Text(
                            loadingText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            error != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = AppDimens.ScreenBottom),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(AppDimens.ItemGap))
                    Button(
                        onClick = { openUrl(context, githubUrl) },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(errorButtonText)
                    }
                }
            }

            items.isNullOrEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            else -> {
                if (listHeading != null) {
                    Text(
                        text = listHeading(items?.size ?: 0),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(Modifier.height(AppDimens.CompactGap))
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(listHeight),
                    verticalArrangement = Arrangement.spacedBy(AppDimens.CompactGap),
                ) {
                    items(items ?: emptyList(), key = itemKey) { item ->
                        itemContent(item) { openUrl(context, itemUrl(item)) }
                    }
                }
            }
        }

        Spacer(Modifier.height(AppDimens.CardPadding))

        CommunitySheetFooter(
            onGitHub = { openUrl(context, githubUrl) },
            onDismiss = onDismiss,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CommunitySheetHeader(
    iconRes: Int,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(Modifier.width(AppDimens.ItemGap))

        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CommunitySheetFooter(
    onGitHub: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppDimens.ItemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(onClick = onGitHub, shapes = ButtonDefaults.shapes()) {
            Text("View on GitHub")
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
            Text("Close")
        }
    }
}

@Composable
private fun ContributorRow(contributor: GitHubContributor, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(AppDimens.CompactPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Initials avatar
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = contributor.login.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            Spacer(Modifier.width(AppDimens.ItemGap))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contributor.login,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${contributor.contributions} contributions",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = "View",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun openUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    runCatching { context.startActivity(intent) }
}
