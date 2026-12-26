package com.example.homeservice.ui.auth

import android.app.Activity
import android.content.Intent
import com.example.homeservice.data.model.AuthSession
import com.example.homeservice.ui.admin.AdminMainActivity
import com.example.homeservice.ui.customer.CustomerMainActivity
import com.example.homeservice.ui.provider.ProviderMainActivity
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.SessionPrefs

object AuthNavigator {

    fun routeBySession(activity: Activity, session: AuthSession) {
        val intent = when {
            session.user.accountStatus == Constants.ACCOUNT_LOCKED -> {
                Intent(activity, AccountStatusActivity::class.java).apply {
                    putExtra(Constants.EXTRA_STATUS_TITLE, "Tài khoản đã bị khóa")
                    putExtra(
                        Constants.EXTRA_STATUS_MESSAGE,
                        "Tài khoản của bạn hiện đang bị khóa. Vui lòng liên hệ quản trị viên để được hỗ trợ."
                    )
                }
            }
            session.effectiveRole == Constants.ROLE_PROVIDER &&
                session.verificationStatus == Constants.VERIFICATION_PENDING -> {
                Intent(activity, AccountStatusActivity::class.java).apply {
                    putExtra(Constants.EXTRA_STATUS_TITLE, "Hồ sơ đang chờ duyệt")
                    putExtra(
                        Constants.EXTRA_STATUS_MESSAGE,
                        "Tài khoản thợ/Provider của bạn đã được tạo thành công và đang chờ Admin kiểm duyệt trước khi có thể nhận việc."
                    )
                }
            }
            session.effectiveRole == Constants.ROLE_PROVIDER &&
                session.verificationStatus == Constants.VERIFICATION_REJECTED -> {
                Intent(activity, AccountStatusActivity::class.java).apply {
                    putExtra(Constants.EXTRA_STATUS_TITLE, "Hồ sơ chưa được duyệt")
                    putExtra(
                        Constants.EXTRA_STATUS_MESSAGE,
                        "Hồ sơ Provider của bạn hiện bị từ chối. Vui lòng cập nhật lại thông tin hoặc liên hệ Admin."
                    )
                }
            }
            session.effectiveRole == Constants.ROLE_CUSTOMER -> {
                Intent(activity, CustomerMainActivity::class.java)
            }
            session.effectiveRole == Constants.ROLE_PROVIDER -> {
                Intent(activity, ProviderMainActivity::class.java)
            }
            session.effectiveRole == Constants.ROLE_ADMIN -> {
                Intent(activity, AdminMainActivity::class.java).apply {
                    putExtra(Constants.EXTRA_FULL_NAME, session.user.fullName)
                    putExtra(Constants.EXTRA_EMAIL, session.user.email)
                }
            }
            else -> {
                Intent(activity, AccountStatusActivity::class.java).apply {
                    putExtra(Constants.EXTRA_STATUS_TITLE, "Vai trò không hợp lệ")
                    putExtra(
                        Constants.EXTRA_STATUS_MESSAGE,
                        "Tài khoản hiện chưa được gán vai trò hợp lệ. Vui lòng liên hệ quản trị viên."
                    )
                }
            }
        }
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        activity.startActivity(intent)
        activity.finish()
    }

    fun goToLogin(activity: Activity) {
        SessionPrefs.clear(activity)
        val intent = Intent(activity, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        activity.startActivity(intent)
        activity.finish()
    }
}
