package api

import (
	"net/http"
	"os"
	"strings"

	"github.com/gin-contrib/cors"
	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/cache"
	"github.com/zmvipcn/mm/server/internal/config"
	mmdb "github.com/zmvipcn/mm/server/internal/db"
	"github.com/zmvipcn/mm/server/internal/util"
	"github.com/zmvipcn/mm/server/internal/ws"
)

type App struct {
	Cfg     *config.Config
	DB      *mmdb.DB
	Cache   *cache.Cache
	Hub     *ws.Hub
	invites inviteStore
}

func New(cfg *config.Config, database *mmdb.DB, c *cache.Cache, hub *ws.Hub) *App {
	return &App{Cfg: cfg, DB: database, Cache: c, Hub: hub}
}

func (a *App) APIRoot(c *gin.Context) {
	util.OK(c, gin.H{
		"name":    "MM API",
		"status":  "ok",
		"message": "API 服务正常运行，请访问 Web 客户端使用",
		"web":     a.Cfg.PublicBaseURL,
		"health":  a.Cfg.PublicBaseURL + "/api/healthz",
	})
}

func (a *App) Router() *gin.Engine {
	if a.Cfg.AppEnv == "production" {
		gin.SetMode(gin.ReleaseMode)
	}
	r := gin.New()
	r.Use(gin.Logger(), gin.Recovery())
	r.MaxMultipartMemory = 24 << 20

	corsCfg := cors.DefaultConfig()
	corsCfg.AllowOrigins = a.Cfg.CORSOrigins
	corsCfg.AllowHeaders = []string{"Origin", "Content-Type", "Authorization", "Accept", "X-Api-Key", "X-Trade-Password"}
	corsCfg.AllowMethods = []string{"GET", "POST", "PUT", "DELETE", "OPTIONS"}
	corsCfg.ExposeHeaders = []string{"Content-Length"}
	corsCfg.AllowCredentials = true
	corsHandler := cors.New(corsCfg)
	r.Use(func(c *gin.Context) {
		if strings.HasPrefix(c.Request.URL.Path, "/api/open") {
			if origin := c.GetHeader("Origin"); origin != "" {
				c.Header("Access-Control-Allow-Origin", origin)
				c.Header("Access-Control-Allow-Credentials", "true")
				c.Header("Access-Control-Allow-Headers", "Origin, Content-Type, Authorization, Accept, X-Api-Key")
				c.Header("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
				c.Header("Vary", "Origin")
			}
			if c.Request.Method == http.MethodOptions {
				c.AbortWithStatus(http.StatusNoContent)
				return
			}
			c.Next()
			return
		}
		corsHandler(c)
	})

	r.Static("/uploads", a.Cfg.UploadDir)
	_ = os.MkdirAll(a.Cfg.DownloadDir, 0755)
	r.Static("/downloads", a.Cfg.DownloadDir)
	r.GET("/healthz", func(c *gin.Context) { c.JSON(http.StatusOK, gin.H{"status": "ok"}) })

	api := r.Group("/api")
	{
		api.GET("", a.APIRoot)
		api.GET("/", a.APIRoot)
		api.GET("/healthz", func(c *gin.Context) {
			util.OK(c, gin.H{"status": "ok"})
		})
		api.GET("/push/huawei/uplink", a.HuaweiUplink)
		api.POST("/push/huawei/uplink", a.HuaweiUplink)
		api.GET("/push/huawei/receipt", a.HuaweiReceipt)
		api.POST("/push/huawei/receipt", a.HuaweiReceipt)
		api.GET("/site/config", a.SiteConfig)
		api.GET("/app/latest", a.AppLatest)
		api.GET("/app/download/:id", a.AppDownload)
		api.POST("/auth/register", a.Register)
		api.POST("/auth/login", a.Login)
		api.GET("/ws", a.ServeWS)

		open := api.Group("/open")
		open.Use(a.APIKeyAuth())
		{
			open.GET("", a.OpenAPIInfo)
			open.POST("/login", a.APIScope("login"), a.OpenLogin)
			open.POST("/feedback", a.APIScope("feedback"), a.OpenSubmitFeedback)
			open.GET("/notices", a.APIScope("notice"), a.OpenNotices)
			open.POST("/system-push", a.APIScope("notice"), a.OpenSystemPush)
			open.POST("/system-push/:slug", a.APIScope("notice"), a.OpenSystemPush)
			open.GET("/app/latest", a.APIScope("app"), a.OpenAppLatest)
			open.GET("/users/:uid", a.APIScope("user:read"), a.OpenUserInfo)
			open.GET("/users/:uid/friends", a.APIScope("user:read"), a.OpenUserFriends)
			open.POST("/users/:uid/trade-password/verify", a.APIScope("wallet"), a.OpenVerifyTradePassword)
			openUser := open.Group("")
			openUser.Use(a.AuthRequired())
			{
				openUser.GET("/me", a.APIScope("user:read"), a.OpenMe)
				openUser.GET("/me/contacts", a.APIScope("user:read"), a.GetMyContacts)
				openUser.PUT("/me/contacts", a.APIScope("user:read"), a.UpdateMyContacts)
				openUser.GET("/friends", a.APIScope("chat"), a.ListFriends)
				openUser.GET("/conversations", a.APIScope("chat"), a.ListConversations)
				openUser.POST("/conversations/direct", a.APIScope("chat"), a.CreateDirectConversation)
				openUser.GET("/conversations/:id/messages", a.APIScope("chat"), a.ListMessages)
				openUser.POST("/conversations/:id/messages", a.APIScope("chat"), a.SendMessage)
				openUser.GET("/wallet", a.APIScope("wallet"), a.WalletInfo)
				openUser.GET("/wallet/transactions", a.APIScope("wallet"), a.WalletTransactions)
				openUser.POST("/wallet/transfer", a.APIScope("wallet"), a.Transfer)
			}
		}

		auth := api.Group("")
		auth.Use(a.AuthRequired())
		{
			auth.GET("/auth/me", a.Me)
			auth.POST("/auth/logout", a.Logout)
			auth.PUT("/auth/password", a.ChangePassword)
			auth.GET("/account/bindings", a.ListAccountBindings)
			auth.POST("/account/bindings", a.BindAccount)
			auth.POST("/account/bindings/:uid/remove", a.RemoveAccountBinding)
			auth.PUT("/users/me", a.UpdateProfile)
			auth.GET("/users/me/contacts", a.GetMyContacts)
			auth.PUT("/users/me/contacts", a.UpdateMyContacts)
			auth.GET("/users/search", a.SearchUsers)
			auth.GET("/users/:uid", a.GetUser)
			auth.GET("/presence", a.Presence)

			auth.GET("/friends", a.ListFriends)
			auth.GET("/friends/local-keys", a.LocalCallKeys)
			auth.GET("/calls/local-key", a.LocalCallKey)
			auth.GET("/friends/requests", a.ListFriendRequests)
			auth.POST("/friends/requests", a.SendFriendRequest)
			auth.POST("/friends/requests/:id/accept", a.AcceptFriendRequest)
			auth.POST("/friends/requests/:id/reject", a.RejectFriendRequest)
			auth.DELETE("/friends/:uid", a.DeleteFriend)

			auth.GET("/conversations", a.ListConversations)
			auth.POST("/conversations/direct", a.CreateDirectConversation)
			auth.POST("/conversations/group", a.CreateGroupConversation)
			auth.GET("/conversations/:id", a.GetConversation)
			auth.DELETE("/conversations/:id", a.DeleteConversation)
			auth.GET("/conversations/:id/messages", a.ListMessages)
			auth.POST("/conversations/:id/messages", a.SendMessage)
			auth.POST("/conversations/:id/read", a.MarkRead)
			auth.GET("/subscriptions", a.ListSubscriptions)
			auth.POST("/conversations/:id/members", a.AddGroupMembers)
			auth.DELETE("/conversations/:id/members/:uid", a.RemoveGroupMember)
			auth.POST("/conversations/:id/leave", a.LeaveGroup)

			auth.GET("/miniapps", a.ListMiniApps)
			auth.GET("/mini/signup/events", a.SignupListEvents)
			auth.GET("/mini/signup/events/:id", a.SignupEventDetail)
			auth.POST("/mini/signup/events/:id/register", a.SignupRegister)
			auth.POST("/mini/signup/events/:id/cancel", a.SignupCancel)
			auth.GET("/mini/signup/my", a.SignupMyRegistrations)
			auth.GET("/mini/gomoku/rooms/current", a.MiniGomokuCurrent)
			auth.POST("/mini/gomoku/rooms/match", a.MiniGomokuMatch)
			auth.POST("/mini/gomoku/rooms/join", a.MiniGomokuJoin)
			auth.GET("/mini/gomoku/rooms/:id", a.MiniGomokuState)
			auth.POST("/mini/gomoku/rooms/:id/move", a.MiniGomokuMove)
			auth.POST("/mini/gomoku/rooms/:id/leave", a.MiniGomokuLeave)
			auth.POST("/mini/gomoku/rooms/:id/rematch", a.MiniGomokuRematch)

			auth.POST("/upload", a.Upload)
			auth.POST("/devices", a.RegisterDevice)
			auth.POST("/push/huawei/diag", a.HuaweiDiag)
			auth.POST("/feedback", a.SubmitFeedback)

			auth.GET("/wallet", a.WalletInfo)
			auth.GET("/wallet/transactions", a.WalletTransactions)
			auth.PUT("/wallet/trade-password", a.SetTradePassword)
			auth.POST("/wallet/trade-password/verify", a.VerifyTradePassword)
			auth.POST("/wallet/transfer", a.Transfer)

			admin := auth.Group("/admin")
			admin.Use(a.AdminRequired())
			{
				admin.GET("/users", a.RequirePermission(PermUsersView), a.AdminListUsers)
				admin.POST("/users", a.RequirePermission(PermUsersCreate), a.AdminCreateUser)
				admin.PUT("/users/:uid", a.RequireAnyPermission(PermUsersEdit, PermUsersStatus), a.AdminUpdateUser)
				admin.DELETE("/users/:uid", a.RequirePermission(PermUsersDelete), a.AdminDeleteUser)
				admin.POST("/users/:uid/reset-password", a.RequirePermission(PermUsersResetPassword), a.AdminResetPassword)
				admin.GET("/permissions", a.SuperOnly(), a.AdminGetPermissions)
				admin.PUT("/permissions/:uid", a.SuperOnly(), a.AdminUpdatePermissions)
				admin.GET("/stats", a.RequirePermission(PermDashboardView), a.AdminStats)
				admin.GET("/files", a.RequirePermission(PermFilesView), a.AdminListFiles)
				admin.POST("/files", a.RequirePermission(PermFilesUpload), a.AdminUploadFile)
				admin.GET("/files/download", a.RequirePermission(PermFilesDownload), a.AdminDownloadFile)
				admin.DELETE("/files", a.RequirePermission(PermFilesDelete), a.AdminDeleteFile)
				admin.GET("/apps", a.RequirePermission(PermAppsView), a.AdminListApps)
				admin.POST("/apps", a.RequirePermission(PermAppsUpload), a.AdminCreateApp)
				admin.PUT("/apps/:id", a.RequirePermission(PermAppsEdit), a.AdminUpdateApp)
				admin.POST("/apps/:id/push", a.RequirePermission(PermAppsPublish), a.AdminPushApp)
				admin.POST("/apps/:id/offline", a.RequirePermission(PermAppsOffline), a.AdminOfflineApp)
				admin.DELETE("/apps/:id", a.RequirePermission(PermAppsDelete), a.AdminDeleteApp)
				admin.GET("/miniapps", a.RequirePermission(PermMiniAppsView), a.AdminListMiniApps)
				admin.POST("/miniapps", a.RequirePermission(PermMiniAppsCreate), a.AdminCreateMiniApp)
				admin.PUT("/miniapps/:id", a.RequirePermission(PermMiniAppsEdit), a.AdminUpdateMiniApp)
				admin.DELETE("/miniapps/:id", a.RequirePermission(PermMiniAppsDelete), a.AdminDeleteMiniApp)
				admin.GET("/mini/signup/events", a.RequirePermission(PermSignupView), a.AdminSignupListEvents)
				admin.POST("/mini/signup/events", a.RequirePermission(PermSignupEdit), a.AdminCreateSignupEvent)
				admin.PUT("/mini/signup/events/:id", a.RequirePermission(PermSignupEdit), a.AdminUpdateSignupEvent)
				admin.DELETE("/mini/signup/events/:id", a.RequirePermission(PermSignupDelete), a.AdminDeleteSignupEvent)
				admin.GET("/mini/signup/events/:id/registrations", a.RequirePermission(PermSignupView), a.AdminSignupRegistrations)
				admin.DELETE("/mini/signup/registrations/:id", a.RequirePermission(PermSignupEdit), a.AdminDeleteSignupRegistration)
				admin.GET("/notices", a.RequirePermission(PermNoticesView), a.AdminListNotices)
				admin.POST("/notices", a.RequirePermission(PermNoticesCreate), a.AdminCreateNotice)
				admin.DELETE("/notices/:id", a.RequirePermission(PermNoticesDelete), a.AdminDeleteNotice)
				admin.GET("/subscriptions", a.RequirePermission(PermSubscriptionsView), a.AdminListSubscriptions)
				admin.POST("/subscriptions", a.RequirePermission(PermSubscriptionsCreate), a.AdminCreateSubscription)
				admin.GET("/subscriptions/:id", a.RequirePermission(PermSubscriptionsView), a.AdminGetSubscription)
				admin.PUT("/subscriptions/:id", a.RequirePermission(PermSubscriptionsEdit), a.AdminUpdateSubscription)
				admin.DELETE("/subscriptions/:id", a.RequirePermission(PermSubscriptionsDelete), a.AdminDeleteSubscription)
				admin.PUT("/subscriptions/:id/modules", a.RequirePermission(PermSubscriptionsModules), a.AdminSaveSubscriptionModules)
				admin.POST("/subscriptions/:id/push", a.RequirePermission(PermSubscriptionsPush), a.AdminPushSubscription)
				admin.GET("/system-messages", a.RequirePermission(PermSystemMessagesView), a.AdminGetSystemMessages)
				admin.POST("/system-messages/endpoints", a.RequirePermission(PermSystemMessagesEdit), a.AdminSaveSystemEndpoint)
				admin.PUT("/system-messages/endpoints/:id", a.RequirePermission(PermSystemMessagesEdit), a.AdminSaveSystemEndpoint)
				admin.DELETE("/system-messages/endpoints/:id", a.RequirePermission(PermSystemMessagesEdit), a.AdminDeleteSystemEndpoint)
				admin.POST("/system-messages/rules", a.RequirePermission(PermSystemMessagesEdit), a.AdminSaveSystemRule)
				admin.PUT("/system-messages/rules/:id", a.RequirePermission(PermSystemMessagesEdit), a.AdminSaveSystemRule)
				admin.DELETE("/system-messages/rules/:id", a.RequirePermission(PermSystemMessagesEdit), a.AdminDeleteSystemRule)
				admin.POST("/system-messages/webhooks", a.RequirePermission(PermSystemMessagesEdit), a.AdminSaveSystemWebhook)
				admin.PUT("/system-messages/webhooks/:id", a.RequirePermission(PermSystemMessagesEdit), a.AdminSaveSystemWebhook)
				admin.DELETE("/system-messages/webhooks/:id", a.RequirePermission(PermSystemMessagesEdit), a.AdminDeleteSystemWebhook)
				admin.GET("/system-messages/tasks", a.RequirePermission(PermSystemMessagesView), a.AdminListSystemTasks)
				admin.POST("/system-messages/tasks/:id/retry", a.RequirePermission(PermSystemMessagesEdit), a.AdminRetrySystemTask)
				admin.POST("/system-messages/test", a.RequirePermission(PermSystemMessagesPush), a.AdminTestSystemPush)
				admin.GET("/sites", a.RequirePermission(PermSitesView), a.AdminListSites)
				admin.PUT("/sites/:id", a.RequirePermission(PermSitesEdit), a.AdminUpdateSite)
				admin.GET("/system-info", a.RequirePermission(PermSystemInfo), a.AdminSystemInfo)
				admin.GET("/push/settings", a.RequirePermission(PermPushView), a.AdminGetPushSettings)
				admin.PUT("/push/settings", a.RequirePermission(PermPushEdit), a.AdminUpdatePushSettings)
				admin.GET("/settings", a.RequirePermission(PermSettingsView), a.AdminGetSettings)
				admin.PUT("/settings", a.RequirePermission(PermSettingsEdit), a.AdminUpdateSettings)
				admin.POST("/settings/test-email", a.RequirePermission(PermSettingsTestEmail), a.AdminTestEmail)
				admin.POST("/settings/test-sms", a.RequirePermission(PermSettingsTestSMS), a.AdminTestSMS)
				admin.GET("/feedback", a.RequirePermission(PermFeedbackView), a.AdminListFeedback)
				admin.PUT("/feedback/:id", a.RequirePermission(PermFeedbackEdit), a.AdminUpdateFeedback)
				admin.DELETE("/feedback/:id", a.RequirePermission(PermFeedbackDelete), a.AdminDeleteFeedback)
				admin.GET("/wallets/:uid", a.RequirePermission(PermUsersWalletView), a.AdminGetWallet)
				admin.POST("/wallets/:uid/adjust", a.RequirePermission(PermUsersWalletAdjust), a.AdminAdjustWallet)
				admin.GET("/api-keys", a.RequirePermission(PermAPIKeysView), a.AdminListAPIKeys)
				admin.POST("/api-keys", a.RequirePermission(PermAPIKeysCreate), a.AdminCreateAPIKey)
				admin.PUT("/api-keys/:id", a.RequirePermission(PermAPIKeysEdit), a.AdminUpdateAPIKey)
				admin.DELETE("/api-keys/:id", a.RequirePermission(PermAPIKeysDelete), a.AdminDeleteAPIKey)
				admin.POST("/api-keys/:id/rotate", a.RequirePermission(PermAPIKeysRotate), a.AdminRotateAPIKey)
			}
		}
	}

	r.NoRoute(func(c *gin.Context) {
		c.JSON(http.StatusNotFound, gin.H{"code": 404, "message": "not found"})
	})
	return r
}
