package com.example.ui.navigation

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.firebase.AdminRepository
import com.example.data.firebase.MemberRepository
import com.example.data.firebase.PrivateWorkspaceRepository
import com.example.data.firebase.authStateFlow
import com.example.data.model.ActiveMemberContext
import com.example.data.model.ContentSectionType
import com.example.data.model.SpaceUsernameLookup
import com.example.data.model.UniLinkSpace
import com.example.ui.screens.admin.AdminShell
import com.example.ui.screens.admin.AdminViewModel
import com.example.ui.screens.member.MemberDashboardScreen
import com.example.ui.screens.member.MemberProfileScreen
import com.example.ui.screens.member.MemberSectionScreen
import com.example.ui.screens.member.MemberViewModel
import com.example.ui.screens.privateworkspace.PrivateFilesScreen
import com.example.ui.screens.privateworkspace.PrivateFoldersScreen
import com.example.ui.screens.privateworkspace.PrivateHubScreen
import com.example.ui.screens.privateworkspace.PrivateNotepadScreen
import com.example.ui.screens.privateworkspace.PrivatePinsScreen
import com.example.ui.screens.privateworkspace.PrivateVaultGateScreen
import com.example.ui.screens.privateworkspace.PrivateWorkspaceViewModel
import com.example.ui.screens.public.AdminLoginScreen
import com.example.ui.screens.public.HomeScreen
import com.example.ui.screens.public.MemberEntryScreen
import com.example.ui.screens.public.MemberLoginScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object UniLinkRoutes {
    const val HOME = "home"
    const val ADMIN_LOGIN = "admin_login"
    const val MEMBER_ENTRY = "member_entry"
    const val MEMBER_LOGIN = "member_login"
    const val ADMIN_DASHBOARD = "admin_dashboard"
    const val MEMBER_DASHBOARD = "member_dashboard"
    const val MEMBER_SECTION_PATTERN = "member_section/{section}"
    const val MEMBER_PRIVATE = "member_private"
    const val MEMBER_PRIVATE_NOTEPAD = "member_private_notepad"
    const val MEMBER_PRIVATE_FILES_PATTERN = "member_private_files/{category}"
    const val MEMBER_PRIVATE_FOLDERS = "member_private_folders"
    const val MEMBER_PRIVATE_PINS = "member_private_pins"
    const val MEMBER_PROFILE = "member_profile"

    fun memberSection(section: ContentSectionType): String = "member_section/${section.name}"
    fun memberPrivateFiles(category: String = "ALL"): String = "member_private_files/$category"
}

@Composable
fun UniLinkApp() {
    val context = LocalContext.current
    val navController = rememberNavController()
    val rootViewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current)

    val db = remember(context) {
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    }
    val adminRepository = remember(db) { AdminRepository(db) }
    val memberRepository = remember(db) { MemberRepository(db) }

    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var activeAdminSpace by remember { mutableStateOf<UniLinkSpace?>(null) }
    var pendingSpaceLookup by remember { mutableStateOf<SpaceUsernameLookup?>(null) }
    var activeMemberContext by remember { mutableStateOf<ActiveMemberContext?>(null) }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser == null) {
            activeAdminSpace = null
            pendingSpaceLookup = null
            activeMemberContext = null
        } else {
            // If Google account changed, clear stale cross-user context
            if (activeAdminSpace != null && activeAdminSpace?.adminUid != currentUser?.uid) {
                activeAdminSpace = null
            }
            if (activeMemberContext != null && activeMemberContext?.authUid != currentUser?.uid) {
                activeMemberContext = null
            }
        }
    }

    // Scoped Member & Private Workspace ViewModels bound strictly to authenticated UID & Member Context
    val uid = currentUser?.uid
    val memberCtx = activeMemberContext

    val memberViewModel: MemberViewModel? = if (uid != null && memberCtx != null && memberCtx.authUid == uid) {
        key(uid, memberCtx.spaceId, memberCtx.regKey) {
            viewModel(
                viewModelStoreOwner = rootViewModelStoreOwner,
                key = "member_${uid}_${memberCtx.spaceId}_${memberCtx.regKey}",
                factory = viewModelFactory {
                    initializer {
                        val app: Application = checkNotNull(this[APPLICATION_KEY])
                        val appDb = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        MemberViewModel(
                            repository = MemberRepository(appDb),
                            memberContext = memberCtx
                        )
                    }
                }
            )
        }
    } else null

    val privateWorkspaceViewModel: PrivateWorkspaceViewModel? = if (uid != null && memberCtx != null && memberCtx.authUid == uid) {
        key(uid) {
            viewModel(
                viewModelStoreOwner = rootViewModelStoreOwner,
                key = "private_vault_$uid",
                factory = viewModelFactory {
                    initializer {
                        val app: Application = checkNotNull(this[APPLICATION_KEY])
                        val appDb = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        PrivateWorkspaceViewModel(
                            repository = PrivateWorkspaceRepository(appDb),
                            ownerUid = uid
                        )
                    }
                }
            )
        }
    } else null

    fun logoutAndGoHome() {
        privateWorkspaceViewModel?.lockVault()
        activeAdminSpace = null
        pendingSpaceLookup = null
        activeMemberContext = null
        navController.navigate(UniLinkRoutes.HOME) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = UniLinkRoutes.HOME
    ) {
        composable(UniLinkRoutes.HOME) {
            HomeScreen(
                onStartAdminClick = {
                    if (activeAdminSpace != null && currentUser != null) {
                        navController.navigate(UniLinkRoutes.ADMIN_DASHBOARD)
                    } else {
                        navController.navigate(UniLinkRoutes.ADMIN_LOGIN)
                    }
                },
                onOpenMemberClick = {
                    if (activeMemberContext != null && currentUser != null) {
                        navController.navigate(UniLinkRoutes.MEMBER_DASHBOARD)
                    } else {
                        navController.navigate(UniLinkRoutes.MEMBER_ENTRY)
                    }
                }
            )
        }

        composable(UniLinkRoutes.ADMIN_LOGIN) {
            AdminLoginScreen(
                adminRepository = adminRepository,
                onBack = { navController.popBackStack() },
                onAdminAuthorizedWithSpace = { space ->
                    // Separate Admin & Member sessions strictly
                    activeMemberContext = null
                    pendingSpaceLookup = null
                    activeAdminSpace = space
                    navController.navigate(UniLinkRoutes.ADMIN_DASHBOARD) {
                        popUpTo(UniLinkRoutes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(UniLinkRoutes.MEMBER_ENTRY) {
            MemberEntryScreen(
                memberRepository = memberRepository,
                isAdminSessionActive = activeAdminSpace != null,
                onAdminSignOutRequested = {
                    activeAdminSpace = null
                },
                onBack = { navController.popBackStack() },
                onSpaceVerified = { lookup ->
                    pendingSpaceLookup = lookup
                    navController.navigate(UniLinkRoutes.MEMBER_LOGIN)
                }
            )
        }

        composable(UniLinkRoutes.MEMBER_LOGIN) {
            val lookup = pendingSpaceLookup
            if (lookup == null) {
                LaunchedEffect(Unit) {
                    navController.navigate(UniLinkRoutes.MEMBER_ENTRY) {
                        popUpTo(UniLinkRoutes.MEMBER_ENTRY) { inclusive = true }
                    }
                }
            } else {
                MemberLoginScreen(
                    spaceLookup = lookup,
                    memberRepository = memberRepository,
                    onBack = { navController.popBackStack() },
                    onMemberAuthenticated = { ctx ->
                        // Separate Member session from Admin session
                        activeAdminSpace = null
                        activeMemberContext = ctx
                        navController.navigate(UniLinkRoutes.MEMBER_DASHBOARD) {
                            popUpTo(UniLinkRoutes.HOME) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                )
            }
        }

        composable(UniLinkRoutes.ADMIN_DASHBOARD) {
            val space = activeAdminSpace
            val user = currentUser
            if (space == null || user == null || space.adminUid != user.uid) {
                LaunchedEffect(Unit) {
                    navController.navigate(UniLinkRoutes.ADMIN_LOGIN) {
                        popUpTo(UniLinkRoutes.HOME) { inclusive = false }
                    }
                }
            } else {
                key(user.uid, space.id) {
                    val adminViewModel: AdminViewModel = viewModel(
                        viewModelStoreOwner = rootViewModelStoreOwner,
                        key = "admin_${user.uid}_${space.id}",
                        factory = viewModelFactory {
                            initializer {
                                val app: Application = checkNotNull(this[APPLICATION_KEY])
                                val appDb = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                val isRoot = user.email?.trim()?.lowercase() == AdminRepository.ROOT_ADMIN_EMAIL
                                AdminViewModel(
                                    repository = AdminRepository(appDb),
                                    spaceId = space.id,
                                    isRootAdmin = isRoot
                                )
                            }
                        }
                    )
                    AdminShell(
                        viewModel = adminViewModel,
                        onLoggedOut = ::logoutAndGoHome
                    )
                }
            }
        }

        composable(UniLinkRoutes.MEMBER_DASHBOARD) {
            val vm = memberViewModel
            if (vm == null) {
                LaunchedEffect(Unit) {
                    navController.navigate(UniLinkRoutes.MEMBER_ENTRY) {
                        popUpTo(UniLinkRoutes.HOME) { inclusive = false }
                    }
                }
            } else {
                MemberDashboardScreen(
                    viewModel = vm,
                    onOpenSection = { section ->
                        navController.navigate(UniLinkRoutes.memberSection(section))
                    },
                    onOpenPrivateWorkspace = {
                        navController.navigate(UniLinkRoutes.MEMBER_PRIVATE)
                    },
                    onOpenProfile = {
                        navController.navigate(UniLinkRoutes.MEMBER_PROFILE)
                    },
                    onLoggedOut = ::logoutAndGoHome
                )
            }
        }

        composable(
            route = UniLinkRoutes.MEMBER_SECTION_PATTERN,
            arguments = listOf(navArgument("section") { type = NavType.StringType })
        ) { backStackEntry ->
            val vm = memberViewModel
            val sectionRaw = backStackEntry.arguments?.getString("section").orEmpty()
            val section = ContentSectionType.fromRaw(sectionRaw)
            if (vm == null) {
                LaunchedEffect(Unit) {
                    navController.navigate(UniLinkRoutes.MEMBER_ENTRY) {
                        popUpTo(UniLinkRoutes.HOME) { inclusive = false }
                    }
                }
            } else {
                MemberSectionScreen(
                    sectionType = section,
                    viewModel = vm,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable(UniLinkRoutes.MEMBER_PROFILE) {
            val ctx = activeMemberContext
            if (ctx == null || currentUser == null) {
                LaunchedEffect(Unit) {
                    navController.navigate(UniLinkRoutes.MEMBER_ENTRY) {
                        popUpTo(UniLinkRoutes.HOME) { inclusive = false }
                    }
                }
            } else {
                MemberProfileScreen(
                    memberContext = ctx,
                    onBack = { navController.popBackStack() },
                    onLoggedOut = ::logoutAndGoHome
                )
            }
        }

        composable(UniLinkRoutes.MEMBER_PRIVATE) {
            val pvm = privateWorkspaceViewModel
            if (pvm == null) {
                LaunchedEffect(Unit) {
                    navController.navigate(UniLinkRoutes.MEMBER_ENTRY) {
                        popUpTo(UniLinkRoutes.HOME) { inclusive = false }
                    }
                }
            } else {
                PrivateVaultGateScreen(
                    viewModel = pvm,
                    onBackToMemberDashboard = { navController.popBackStack() }
                ) {
                    PrivateHubScreen(
                        viewModel = pvm,
                        onBackToMemberDashboard = { navController.popBackStack() },
                        onOpenNotepad = { navController.navigate(UniLinkRoutes.MEMBER_PRIVATE_NOTEPAD) },
                        onOpenBooks = { navController.navigate(UniLinkRoutes.memberPrivateFiles("BOOKS")) },
                        onOpenPictures = { navController.navigate(UniLinkRoutes.memberPrivateFiles("PICTURES")) },
                        onOpenFiles = { navController.navigate(UniLinkRoutes.memberPrivateFiles("ALL")) },
                        onOpenFolders = { navController.navigate(UniLinkRoutes.MEMBER_PRIVATE_FOLDERS) },
                        onOpenPins = { navController.navigate(UniLinkRoutes.MEMBER_PRIVATE_PINS) }
                    )
                }
            }
        }

        composable(UniLinkRoutes.MEMBER_PRIVATE_NOTEPAD) {
            val pvm = privateWorkspaceViewModel
            if (pvm == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
            } else {
                PrivateVaultGateScreen(
                    viewModel = pvm,
                    onBackToMemberDashboard = { navController.popBackStack() }
                ) {
                    PrivateNotepadScreen(
                        viewModel = pvm,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }

        composable(
            route = UniLinkRoutes.MEMBER_PRIVATE_FILES_PATTERN,
            arguments = listOf(navArgument("category") { type = NavType.StringType })
        ) { backStackEntry ->
            val pvm = privateWorkspaceViewModel
            val category = backStackEntry.arguments?.getString("category") ?: "ALL"
            if (pvm == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
            } else {
                PrivateVaultGateScreen(
                    viewModel = pvm,
                    onBackToMemberDashboard = { navController.popBackStack() }
                ) {
                    PrivateFilesScreen(
                        viewModel = pvm,
                        initialCategoryFilter = category,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }

        composable(UniLinkRoutes.MEMBER_PRIVATE_FOLDERS) {
            val pvm = privateWorkspaceViewModel
            if (pvm == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
            } else {
                PrivateVaultGateScreen(
                    viewModel = pvm,
                    onBackToMemberDashboard = { navController.popBackStack() }
                ) {
                    PrivateFoldersScreen(
                        viewModel = pvm,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }

        composable(UniLinkRoutes.MEMBER_PRIVATE_PINS) {
            val pvm = privateWorkspaceViewModel
            if (pvm == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
            } else {
                PrivateVaultGateScreen(
                    viewModel = pvm,
                    onBackToMemberDashboard = { navController.popBackStack() }
                ) {
                    PrivatePinsScreen(
                        viewModel = pvm,
                        onBack = { navController.popBackStack() },
                        onOpenNotepad = { navController.navigate(UniLinkRoutes.MEMBER_PRIVATE_NOTEPAD) }
                    )
                }
            }
        }
    }
}
