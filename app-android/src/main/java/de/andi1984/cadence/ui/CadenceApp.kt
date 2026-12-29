package de.andi1984.cadence.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import de.andi1984.cadence.ui.attachments.rememberSafAttachmentFilePicker
import de.andi1984.cadence.ui.backup.rememberSafBackupFilePicker
import de.andi1984.cadence.ui.components.AppIcons
import de.andi1984.cadence.ui.components.LocalRowInteractions
import de.andi1984.cadence.ui.components.LocalRowSelection
import de.andi1984.cadence.ui.components.RowInteractions
import de.andi1984.cadence.ui.components.RowSelectionState
import de.andi1984.cadence.ui.components.FittedLabel
import de.andi1984.cadence.ui.components.SyncControls
import de.andi1984.cadence.ui.components.SyncFailureSnackbar
import de.andi1984.cadence.ui.components.UndoSnackbar
import de.andi1984.cadence.ui.calendar.MonthGridScreen
import de.andi1984.cadence.ui.stats.StatsScreen
import de.andi1984.cadence.ui.detail.TaskDetailScreen
import de.andi1984.cadence.ui.nav.CadenceNavigator
import de.andi1984.cadence.ui.nav.PaneHandover
import de.andi1984.cadence.ui.nav.Route
import de.andi1984.cadence.ui.nav.WindowWidthClass
import de.andi1984.cadence.ui.platform.AppInfo
import de.andi1984.cadence.ui.platform.AttachmentFilePicker
import de.andi1984.cadence.ui.inbox.InboxScreen
import de.andi1984.cadence.ui.inbox.TriageScreen
import de.andi1984.cadence.ui.projects.ProjectDetailScreen
import de.andi1984.cadence.ui.projects.ProjectsScreen
import de.andi1984.cadence.ui.quickadd.QuickAddSheet
import de.andi1984.cadence.ui.search.SearchScreen
import de.andi1984.cadence.ui.tags.TagDetailScreen
import de.andi1984.cadence.ui.tags.TagsScreen
import de.andi1984.cadence.ui.settings.SettingsScreen
import de.andi1984.cadence.ui.today.TodayScreen
import de.andi1984.cadence.ui.upcoming.UpcomingScreen
import de.andi1984.cadence.ui.resources.Res
import de.andi1984.cadence.ui.resources.*
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

object Routes {
    const val TODAY = "today"
    const val UPCOMING = "upcoming"
    const val INBOX = "inbox"
    const val PROJECTS = "projects"
    const val CALENDAR = "calendar"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val TRIAGE = "triage"
    const val TASK = "task/{taskId}"
    const val PROJECT = "project/{projectId}"
    const val TAGS = "tags"
    const val STATS = "stats"
    const val TAG = "tag/{tagId}"

    fun task(id: String) = "task/$id"

    fun project(id: String) = "project/$id"

    fun tag(id: String) = "tag/$id"
}

/**
 * Back from a screen the app may have *started* on. A reminder or a widget row opens a task, and
 * a widget header a project or a tag, as the NavHost's start destination — so there is nothing
 * beneath it, and a plain `popBackStack()` popped the only entry and left a blank window behind
 * the back arrow. Landing on Today instead is where the app would have opened anyway.
 */
private fun NavHostController.popOrHome() {
    if (!popBackStack()) navigate(Routes.TODAY)
}

/** The `NavHost` spelling of a shared [Route] — the one translation between the two vocabularies. */
private fun Route.navRoute(): String = when (this) {
    Route.Today -> Routes.TODAY
    Route.Upcoming -> Routes.UPCOMING
    Route.Inbox -> Routes.INBOX
    Route.Projects -> Routes.PROJECTS
    Route.Calendar -> Routes.CALENDAR
    Route.Stats -> Routes.STATS
    Route.Search -> Routes.SEARCH
    Route.Settings -> Routes.SETTINGS
    Route.Triage -> Routes.TRIAGE
    Route.Tags -> Routes.TAGS
    is Route.TaskDetail -> Routes.task(taskId)
    is Route.ProjectDetail -> Routes.project(projectId)
    is Route.TagDetail -> Routes.tag(tagId)
}

/** The detail route a back-stack entry shows, or null — only details can move into the pane. */
private fun NavBackStackEntry.detailRoute(): Route? = when (destination.route) {
    Routes.TASK -> arguments?.getString("taskId")?.let(Route::TaskDetail)
    Routes.PROJECT -> arguments?.getString("projectId")?.let(Route::ProjectDetail)
    Routes.TAG -> arguments?.getString("tagId")?.let(Route::TagDetail)
    else -> null
}

private data class BottomDestination(
    val route: String,
    val label: StringResource,
    val icon: ImageVector,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadenceApp(
    viewModel: CadenceViewModel,
    state: CadenceUiState,
    appInfo: AppInfo,
    // A reminder notification launches straight into its task rather than navigating there once
    // the NavHost is up — see the crash that fix was for (#29 follow-up).
    startDestination: String = Routes.TODAY,
    // The quick-add widget opens the composer, not a screen. It rides on top of
    // [startDestination] rather than replacing it, so "add a task" leaves the user where they
    // would otherwise have landed once the sheet is dismissed.
    openQuickAdd: Boolean = false,
    // The project an opened-on-launch sheet files into — a project widget's "+" button.
    initialQuickAddProjectId: String? = null,
    // Text the sheet opens with: what Assistant heard for voice capture (#46), or a tag widget's
    // `@handle ` — see MainActivity's reading of AppActionsIntents.EXTRA_ITEM_TEXT and
    // WidgetIntents.EXTRA_QUICK_ADD_TEXT. Either way it goes through the same composer.
    quickAddText: String? = null,
) {
    val navController = rememberNavController()
    val backupFilePicker = rememberSafBackupFilePicker()
    val attachmentFilePicker = rememberSafAttachmentFilePicker()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // `:ui`'s navigator, driven pane-only (ADR 0011): the `NavHost` keeps every destination and
    // the system back gesture; the navigator is the source of truth for the detail pane alone.
    // Saveable, because rotating a tablet is the very resize the pane rule exists for.
    val navigator = rememberSaveable(saver = CadenceNavigator.Saver) { CadenceNavigator() }
    // A detail opens beside the list on an expanded window and over it otherwise.
    val openDetail: (Route) -> Unit = { route ->
        if (!navigator.openInPane(route)) navController.navigate(route.navRoute())
    }
    // Every other destination replaces what the list side shows, and the pane beside it closes —
    // a task left open next to Settings would belong to neither.
    val push: (String) -> Unit = { route ->
        navigator.closePane()
        navController.navigate(route)
    }
    // A list-side screen's own back arrow means what the system gesture means: the pane first,
    // then the NavHost — the same order the desktop's `back()` keeps.
    fun listBack(orHome: Boolean) {
        when {
            navigator.paneOwnsBack -> navigator.closePane()
            orHome -> navController.popOrHome()
            else -> navController.popBackStack()
        }
    }
    // Recomputed at midnight rather than captured once (#115): this was `remember { LocalDate.now() }`
    // and never changed again, so an app left open (or merely backgrounded with the process
    // alive — no Activity recreation) past midnight kept drawing yesterday.
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = LocalDateTime.now()
            val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
            // A second past midnight, not exactly on it: `LocalDate.now()` a hair early would
            // return the day that is ending and the loop would spin until the clock caught up.
            delay(Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L) + 1_000L)
            today = LocalDate.now()
        }
    }

    var quickAddOpen by remember { mutableStateOf(openQuickAdd || quickAddText != null) }
    var quickAddProjectId by remember { mutableStateOf(initialQuickAddProjectId) }
    // Consumed once: a later, manually opened sheet must not resurrect Assistant's transcript.
    var pendingVoiceQuickAddText by remember { mutableStateOf(quickAddText) }

    val destinations = listOf(
        BottomDestination(Routes.TODAY, Res.string.nav_today, AppIcons.Today),
        BottomDestination(Routes.UPCOMING, Res.string.nav_upcoming, AppIcons.CalendarMonth),
        BottomDestination(Routes.INBOX, Res.string.nav_inbox, AppIcons.Inbox),
        BottomDestination(Routes.PROJECTS, Res.string.nav_projects, AppIcons.Folder),
        BottomDestination(Routes.CALENDAR, Res.string.nav_calendar, AppIcons.CalendarMonth),
    )
    val showChrome = currentRoute in destinations.map { it.route }
    val inboxCount = state.inboxTasks().count { !it.isDone }

    // Android's manual gesture is the pull, so no refresh icon joins sort and search up there
    // (ADR 0002, decision 13). Signed out, `SyncControls` renders nothing and arms no gesture.
    val syncControls = remember(viewModel, navController) {
        SyncControls(
            onRefresh = { viewModel.syncNow() },
            onOpenSettings = { push(Routes.SETTINGS) },
            pullToRefresh = true,
        )
    }

    // Every failed round says so, wherever the user happens to be (ADR 0002, decision 14).
    SyncFailureSnackbar(failures = viewModel.syncFailures, hostState = snackbarHostState)

    // A delete is held back for a few seconds while this banner is up; tapping Undo cancels
    // the deferred write, so it costs no database transaction at all.
    UndoSnackbar(
        message = state.snackbarMessage,
        hostState = snackbarHostState,
        onUndo = viewModel::undo,
        onDismiss = viewModel::dismissSnackbar,
    )

    // Long-press on a row enters selection mode (#40); the shell provides the state and the
    // batch dispatch even though it draws no row menus or drag gestures of its own.
    val selection = remember { RowSelectionState() }
    val rowInteractions = remember(viewModel, state, today) {
        RowInteractions(
            enabled = false,
            state = state,
            today = today,
            onBatchAction = { ids, action -> viewModel.applyToTasks(ids.toSet(), action) },
        )
    }

    CompositionLocalProvider(
        LocalRowSelection provides selection,
        LocalRowInteractions provides rowInteractions,
    ) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showChrome) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    destinations.forEach { destination ->
                        val selected = backStackEntry?.destination?.hierarchy
                            ?.any { it.route == destination.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navigator.closePane()
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                if (destination.route == Routes.INBOX && inboxCount > 0) {
                                    BadgedBox(badge = { Badge { Text("$inboxCount") } }) {
                                        Icon(destination.icon, contentDescription = null)
                                    }
                                } else {
                                    Icon(destination.icon, contentDescription = null)
                                }
                            },
                            label = { FittedLabel(stringResource(destination.label)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showChrome) {
                ExtendedFloatingActionButton(
                    onClick = {
                        quickAddProjectId = null
                        quickAddOpen = true
                    },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    icon = { Icon(AppIcons.Add, contentDescription = null) },
                    text = { Text(stringResource(Res.string.nav_add_task)) },
                )
            }
        },
    ) { innerPadding ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        // The whole window is what the two panes would share here — there is no sidebar — so it
        // is what `:ui` classifies, against the same constant the desktop reads. The bottom bar
        // and the FAB stay at every width (#48): a rail would be a second layout to keep.
        val contentWidth = maxWidth
        val twoPane = WindowWidthClass.of(contentWidth).showsTwoPanes
        LaunchedEffect(twoPane) {
            // ADR 0003 decision 7 on a rotated tablet or an unfolded foldable: an open detail
            // moves between the pane and the NavHost rather than vanishing. The controller is read
            // directly — the state-backed entry above may not have caught up on the first frame.
            val handover = navigator.onHostedWidthChanged(
                enabled = twoPane,
                hostTop = navController.currentBackStackEntry?.detailRoute(),
                hostCanPop = navController.previousBackStackEntry != null,
            )
            when (handover) {
                PaneHandover.None -> Unit
                is PaneHandover.PushToHost -> navController.navigate(handover.route.navRoute())
                is PaneHandover.PopFromHost -> navController.popBackStack()
            }
        }
        val paneRoute = navigator.detail
        Row(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = if (paneRoute != null) {
                Modifier.width(contentWidth * WindowWidthClass.LIST_PANE_FRACTION).fillMaxHeight()
            } else {
                Modifier.fillMaxSize()
            },
        ) {
            NavHost(navController = navController, startDestination = startDestination) {
                composable(Routes.TODAY) {
                    TodayScreen(
                        state = state,
                        today = today,
                        onTaskClick = { openDetail(Route.TaskDetail(it.id)) },
                        onToggle = viewModel::toggleTask,
                        onRescheduleAll = viewModel::rescheduleOverdue,
                        onSortChange = viewModel::setSortMode,
                        onSearch = { push(Routes.SEARCH) },
                        onSettings = { push(Routes.SETTINGS) },
                        syncControls = syncControls,
                    )
                }
                composable(Routes.UPCOMING) {
                    UpcomingScreen(
                        state = state,
                        today = today,
                        onTaskClick = { openDetail(Route.TaskDetail(it.id)) },
                        onToggle = viewModel::toggleTask,
                        syncControls = syncControls,
                    )
                }
                composable(Routes.CALENDAR) {
                    MonthGridScreen(
                        state = state,
                        today = today,
                        onTaskClick = { openDetail(Route.TaskDetail(it.id)) },
                        onDayClick = { date ->
                            // Open the day's list - for now, navigate to Upcoming with the date
                            // In the future, we could have a dedicated day list screen
                            push(Routes.UPCOMING)
                        },
                        onToggle = viewModel::toggleTask,
                        onReschedule = { taskIds, date ->
                            taskIds.forEach { taskId ->
                                state.tasks.firstOrNull { it.id == taskId }?.let { task ->
                                    viewModel.setDueDate(task, date)
                                }
                            }
                        },
                        onSortChange = viewModel::setSortMode,
                        onSearch = { push(Routes.SEARCH) },
                        onSettings = { push(Routes.SETTINGS) },
                        onPreviousMonth = {},
                        onNextMonth = {},
                        syncControls = syncControls,
                    )
                }
                composable(Routes.INBOX) {
                    InboxScreen(
                        state = state,
                        today = today,
                        onTaskClick = { openDetail(Route.TaskDetail(it.id)) },
                        onToggle = viewModel::toggleTask,
                        onTriage = { push(Routes.TRIAGE) },
                        onDeleteCompleted = viewModel::deleteCompletedInboxTasks,
                        syncControls = syncControls,
                    )
                }
                composable(Routes.PROJECTS) {
                    ProjectsScreen(
                        state = state,
                        today = today,
                        onProjectClick = { openDetail(Route.ProjectDetail(it.id)) },
                        onInbox = { push(Routes.INBOX) },
                        onToday = { push(Routes.TODAY) },
                        onCreateProject = viewModel::addProject,
                        onEditProject = viewModel::editProject,
                        onDeleteProject = viewModel::deleteProject,
                        onTags = { push(Routes.TAGS) },
                        onStatistics = { push(Routes.STATS) },
                        onSettings = { push(Routes.SETTINGS) },
                        syncControls = syncControls,
                    )
                }
                composable(Routes.STATS) {
                    StatsScreen(
                        state = state,
                        today = today,
                        onBack = { listBack(orHome = false) },
                    )
                }
                composable(Routes.TAGS) {
                    TagsScreen(
                        state = state,
                        onBack = { listBack(orHome = false) },
                        onTagClick = { openDetail(Route.TagDetail(it.id)) },
                        onCreateTag = viewModel::addTag,
                        onEditTag = viewModel::editTag,
                        onDeleteTag = viewModel::deleteTag,
                        onReorder = viewModel::reorderTags,
                    )
                }
                composable(Routes.TAG) { entry ->
                    TagDetailDestination(
                        tagId = entry.arguments?.getString("tagId"),
                        viewModel = viewModel,
                        state = state,
                        today = today,
                        onBack = { listBack(orHome = true) },
                        onOpen = openDetail,
                    )
                }
                composable(Routes.SEARCH) {
                    SearchScreen(
                        state = state,
                        today = today,
                        onBack = { listBack(orHome = false) },
                        onTaskClick = { openDetail(Route.TaskDetail(it.id)) },
                        onToggle = viewModel::toggleTask,
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        state = state,
                        appInfo = appInfo,
                        filePicker = backupFilePicker,
                        onBack = { listBack(orHome = false) },
                        onThemeChange = viewModel::setTheme,
                        onDensityChange = viewModel::setDensity,
                        onShowCompletedChange = viewModel::setShowCompleted,
                        onRepeatFromCompletionChange = viewModel::setRepeatFromCompletion,
                        onExport = viewModel::exportBackup,
                        onExportIcs = { target -> viewModel.exportIcs(target, true) },
                        onImport = viewModel::importBackup,
                        onClearBackupOutcome = viewModel::clearBackupOutcome,
                        onClearIcsOutcome = viewModel::clearIcsOutcome,
                        onRemindersChange = viewModel::setRemindersEnabled,
                        onReminderLeadMinutesChange = viewModel::setReminderLeadMinutes,
                        onWeatherEnabledChange = viewModel::setWeatherEnabled,
                        onWeatherLocationChange = viewModel::setWeatherLocation,
                        onWeeklyGoalEnabledChange = viewModel::setWeeklyGoalEnabled,
                        onWeeklyGoalPointsChange = viewModel::setWeeklyGoalPoints,
                        onGiftSearchSitesChange = viewModel::setGiftSearchSites,
                        onSignIn = viewModel::signIn,
                        onSyncNow = { viewModel.syncNow() },
                        onSignOut = { viewModel.signOut() },
                        onWipe = { viewModel.wipeEverything() },
                    )
                }
                composable(Routes.TRIAGE) {
                    TriageScreen(
                        state = state,
                        today = today,
                        onClose = { listBack(orHome = false) },
                        onSetPriority = viewModel::setPriority,
                        onSetDueDate = viewModel::setDueDate,
                        onSetProject = viewModel::setProject,
                    )
                }
                composable(Routes.TASK) { entry ->
                    TaskDetailDestination(
                        taskId = entry.arguments?.getString("taskId"),
                        viewModel = viewModel,
                        state = state,
                        today = today,
                        attachmentFilePicker = attachmentFilePicker,
                        onBack = { listBack(orHome = true) },
                        onOpen = openDetail,
                    )
                }
                composable(Routes.PROJECT) { entry ->
                    val projectId = entry.arguments?.getString("projectId")
                    ProjectDetailDestination(
                        projectId = projectId,
                        viewModel = viewModel,
                        state = state,
                        today = today,
                        onBack = { listBack(orHome = true) },
                        onOpen = openDetail,
                        onAddTask = {
                            quickAddProjectId = projectId
                            quickAddOpen = true
                        },
                    )
                }
            }
        }
        if (paneRoute != null) {
            VerticalDivider(modifier = Modifier.fillMaxHeight())
            Box(modifier = Modifier.fillMaxSize()) {
                // Composed after the NavHost, so registered after its handler and asked first:
                // while the pane holds something, back closes it; otherwise this is disabled and
                // the NavHost pops as it always has. `CadenceNavigatorTest` pins the rule.
                BackHandler(enabled = navigator.paneOwnsBack) { navigator.closePane() }
                when (paneRoute) {
                    is Route.TaskDetail -> TaskDetailDestination(
                        taskId = paneRoute.taskId,
                        viewModel = viewModel,
                        state = state,
                        today = today,
                        attachmentFilePicker = attachmentFilePicker,
                        onBack = navigator::closePane,
                        onOpen = openDetail,
                    )
                    is Route.ProjectDetail -> ProjectDetailDestination(
                        projectId = paneRoute.projectId,
                        viewModel = viewModel,
                        state = state,
                        today = today,
                        onBack = navigator::closePane,
                        onOpen = openDetail,
                        onAddTask = {
                            quickAddProjectId = paneRoute.projectId
                            quickAddOpen = true
                        },
                    )
                    is Route.TagDetail -> TagDetailDestination(
                        tagId = paneRoute.tagId,
                        viewModel = viewModel,
                        state = state,
                        today = today,
                        onBack = navigator::closePane,
                        onOpen = openDetail,
                    )
                    // Only detail routes ever reach the pane (`Route.isDetail`).
                    else -> Unit
                }
            }
        }
        }
        }
    }
    }

    if (quickAddOpen) {
        QuickAddSheet(
            projects = state.projects,
            tags = state.tags,
            today = today,
            defaultProjectId = quickAddProjectId,
            onDismiss = {
                quickAddOpen = false
                pendingVoiceQuickAddText = null
            },
            onSubmit = { parsed ->
                viewModel.addParsedTask(parsed, quickAddProjectId)
                quickAddOpen = false
                pendingVoiceQuickAddText = null
            },
            initialText = pendingVoiceQuickAddText ?: "",
        )
    }
}

/*
 * The three detail screens, written once for both places they are drawn: as a NavHost
 * destination, and in the pane beside the list. Only `onBack` differs — pop the NavHost, or close
 * the pane — and `onOpen`, which decides for itself which of the two a further detail goes to.
 */

@Composable
private fun TaskDetailDestination(
    taskId: String?,
    viewModel: CadenceViewModel,
    state: CadenceUiState,
    today: LocalDate,
    attachmentFilePicker: AttachmentFilePicker,
    onBack: () -> Unit,
    onOpen: (Route) -> Unit,
) {
    val task = state.tasks.firstOrNull { it.id == taskId }
    TaskDetailScreen(
        task = task,
        state = state,
        today = today,
        onBack = onBack,
        onSave = viewModel::saveTask,
        onToggle = viewModel::toggleTask,
        onDelete = {
            viewModel.deleteTask(it)
            // Removing a subtask keeps you on the task you were looking at.
            if (it.id == task?.id) onBack()
        },
        onSnooze = { viewModel.snooze(it) },
        onOpenTask = { onOpen(Route.TaskDetail(it.id)) },
        onAddSubtask = viewModel::addSubtask,
        onMoveToProject = viewModel::setProject,
        onMoveToSection = viewModel::setSection,
        onToggleTag = viewModel::toggleTag,
        onCreateTag = viewModel::addTag,
        onAddReminder = viewModel::addReminder,
        onUpdateReminder = viewModel::updateReminder,
        onRemoveReminder = viewModel::removeReminder,
        attachmentPicker = attachmentFilePicker,
        onAddFileAttachment = viewModel::addFileAttachment,
        onAddLinkAttachment = viewModel::addLinkAttachment,
        onOpenAttachment = viewModel::openAttachment,
        onRelocateAttachment = viewModel::relocateAttachment,
        onRemoveAttachment = viewModel::deleteAttachment,
        attachmentBlobFile = viewModel::blobFile,
        onFindOnline = viewModel::findOnline,
        onFindShoppingOnline = viewModel::findShoppingOnline,
    )
}

@Composable
private fun ProjectDetailDestination(
    projectId: String?,
    viewModel: CadenceViewModel,
    state: CadenceUiState,
    today: LocalDate,
    onBack: () -> Unit,
    onOpen: (Route) -> Unit,
    onAddTask: () -> Unit,
) {
    ProjectDetailScreen(
        projectId = projectId,
        state = state,
        today = today,
        onBack = onBack,
        onTaskClick = { onOpen(Route.TaskDetail(it.id)) },
        onProjectClick = { onOpen(Route.ProjectDetail(it.id)) },
        onToggle = viewModel::toggleTask,
        onAddTask = onAddTask,
        onCreateProject = viewModel::addProject,
        onEditProject = viewModel::editProject,
        onDeleteProject = viewModel::deleteProject,
        onCreateSection = viewModel::addSection,
        onRenameSection = viewModel::renameSection,
        onDeleteSection = viewModel::deleteSection,
    )
}

@Composable
private fun TagDetailDestination(
    tagId: String?,
    viewModel: CadenceViewModel,
    state: CadenceUiState,
    today: LocalDate,
    onBack: () -> Unit,
    onOpen: (Route) -> Unit,
) {
    TagDetailScreen(
        tagId = tagId,
        state = state,
        today = today,
        onBack = onBack,
        onTaskClick = { onOpen(Route.TaskDetail(it.id)) },
        onToggle = viewModel::toggleTask,
    )
}
