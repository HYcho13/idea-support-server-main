package com.ideasupport.lib.common.objects

object ApiPaths {
	// server
	const val LOCALHOST = "http://localhost:"

	// common
	private const val COMMON = "/common"
	const val DEPLOY_DEMO = "$COMMON/deploy-demo"

	// test
	const val HEALTH = "$COMMON/health"
	const val ERROR = "$COMMON/error"
	const val USER_LEVEL_LOCK = "$COMMON/user-level-lock"

	// ip
	private const val IP = "$COMMON/ip"
	const val INIT_IP = "$IP/init"

	// app
	private const val APP = "/app"

	// dev
	private const val DEV = "$APP/dev"
	const val GET_PW = "$DEV/get-pw/{pw}"

	// user
	private const val USER = "$APP/user"
	const val PROFILE = "$USER/profile"
	const val SIGN_UP = "$USER/sign-up"
	const val LOGIN = "$USER/login"
	const val REFRESH_TOKEN = "$USER/refresh-token"

	const val CATEGORIES = "$APP/categories"
	const val CATEGORY_PREVIEW = "$CATEGORIES/preview"
	const val DRAW_WORDS = "$APP/words/draw"
	const val DRAW_COLLISION_WORDS = "$APP/words/collision-draw"
	const val MY_WORDS = "$APP/words/mine"
	const val IDEAS = "$APP/ideas"
	const val COLLISION_IDEAS = "$IDEAS/collision"
	const val COLLISION_IDEAS_STREAM = "$COLLISION_IDEAS/stream"
	const val IDEA = "$IDEAS/{id}"
	const val IDEAS_STREAM = "$IDEAS/stream"
	const val RECOMBINE_IDEA = "$IDEA/recombine"
	const val RECOMBINE_IDEA_STREAM = "$RECOMBINE_IDEA/stream"
	const val IDEA_RECIPE = "$IDEA/recipe"
	const val IDEA_GUIDE = "$IDEA/guide"
	const val IDEA_NAMES = "$IDEA/names"
	const val SHARES = "$APP/shares"
	const val POSTS = "$APP/posts"
	const val POST_REACTION = "$POSTS/{id}/reaction"
	const val PUBLIC_SHARE = "/s/{code}"

	// admin
	private const val ADMIN = "/admin"
	const val ADMIN_AI_KEY = "$ADMIN/ai-key"
}
