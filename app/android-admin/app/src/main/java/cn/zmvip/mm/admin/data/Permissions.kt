package cn.zmvip.mm.admin.data

object Perm {
    const val DASHBOARD_VIEW = "dashboard.view"

    const val USERS_VIEW = "users.view"
    const val USERS_CREATE = "users.create"
    const val USERS_EDIT = "users.edit"
    const val USERS_STATUS = "users.status"
    const val USERS_RESET_PASSWORD = "users.reset_password"
    const val USERS_DELETE = "users.delete"
    const val USERS_ROLE = "users.role"
    const val USERS_WALLET_VIEW = "users.wallet_view"
    const val USERS_WALLET_ADJUST = "users.wallet_adjust"

    const val APPS_VIEW = "apps.view"
    const val APPS_UPLOAD = "apps.upload"
    const val APPS_EDIT = "apps.edit"
    const val APPS_PUBLISH = "apps.publish"
    const val APPS_OFFLINE = "apps.offline"
    const val APPS_DELETE = "apps.delete"

    const val FILES_VIEW = "files.view"
    const val FILES_UPLOAD = "files.upload"
    const val FILES_DOWNLOAD = "files.download"
    const val FILES_DELETE = "files.delete"

    const val NOTICES_VIEW = "notices.view"
    const val NOTICES_CREATE = "notices.create"
    const val NOTICES_DELETE = "notices.delete"

    const val FEEDBACK_VIEW = "feedback.view"
    const val FEEDBACK_EDIT = "feedback.edit"
    const val FEEDBACK_DELETE = "feedback.delete"

    const val SUBSCRIPTIONS_VIEW = "subscriptions.view"
    const val SUBSCRIPTIONS_CREATE = "subscriptions.create"
    const val SUBSCRIPTIONS_EDIT = "subscriptions.edit"
    const val SUBSCRIPTIONS_MODULES = "subscriptions.modules"
    const val SUBSCRIPTIONS_PUSH = "subscriptions.push"
    const val SUBSCRIPTIONS_DELETE = "subscriptions.delete"

    const val SYSTEM_MESSAGES_VIEW = "system_messages.view"
    const val SYSTEM_MESSAGES_EDIT = "system_messages.edit"
    const val SYSTEM_MESSAGES_PUSH = "system_messages.push"

    const val MINIAPPS_VIEW = "miniapps.view"
    const val MINIAPPS_CREATE = "miniapps.create"
    const val MINIAPPS_EDIT = "miniapps.edit"
    const val MINIAPPS_DELETE = "miniapps.delete"
    const val MINIAPPS_SIGNUP_VIEW = "miniapps.signup.view"
    const val MINIAPPS_SIGNUP_EDIT = "miniapps.signup.edit"
    const val MINIAPPS_SIGNUP_DELETE = "miniapps.signup.delete"

    const val SITES_VIEW = "sites.view"
    const val SITES_EDIT = "sites.edit"

    const val API_KEYS_VIEW = "api_keys.view"
    const val API_KEYS_CREATE = "api_keys.create"
    const val API_KEYS_EDIT = "api_keys.edit"
    const val API_KEYS_ROTATE = "api_keys.rotate"
    const val API_KEYS_DELETE = "api_keys.delete"

    const val PUSH_VIEW = "push.view"
    const val PUSH_EDIT = "push.edit"

    const val SETTINGS_VIEW = "settings.view"
    const val SETTINGS_EDIT = "settings.edit"
    const val SETTINGS_TEST_EMAIL = "settings.test_email"
    const val SETTINGS_TEST_SMS = "settings.test_sms"

    const val SYSTEM_INFO = "system.info"

    const val PERMISSIONS_MANAGE = "permissions.manage"
}

fun AdminUser.hasPermission(key: String): Boolean =
    role == "super_admin" || isSuper || permissions?.contains(key) == true

fun AdminUser.hasAnyPermission(keys: Collection<String>): Boolean =
    role == "super_admin" || isSuper || keys.any { permissions?.contains(it) == true }

fun AdminUser.canAny(vararg keys: String): Boolean = hasAnyPermission(keys.toList())
