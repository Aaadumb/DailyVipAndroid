package com.moekoe.dailyvip

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

object AppError {
    fun messageForApi(code: Int?, fallback: String? = null, httpStatus: Int? = null): String {
        when (code) {
            143003 -> return "活动已结束"
            20006 -> return "请求校验失败，请稍后重试"
            20010, 20002 -> return "请求参数异常，请稍后重试"
            20014 -> return "登录尝试过多，请更换网络后重试"
            20015 -> return "验证码发送次数过多，请明天再试"
            20017, 20018 -> return "登录已过期"
            20020 -> return "验证码已过期，请重新获取"
            20021, 34182 -> return "验证码错误"
            20028, 34139 -> return "账号触发风控，请稍后再试"
            304003 -> return "日期校验失败，请检查系统时间"
            30704, 30705, 30706 -> return "网络环境异常，请稍后重试"
            30707 -> return "QQ 授权失败，请重试"
            30799 -> return "今日操作次数过多，请明天再试"
            34105 -> return "账号已冻结"
        }

        if (httpStatus != null && httpStatus >= 500) {
            return "服务暂时不可用，请稍后重试"
        }

        val serverMessage = fallback?.trim()?.takeIf { it.isNotEmpty() }
        if (serverMessage != null) {
            return serverMessage.take(36)
        }
        return if (code != null && code != 0) "请求失败（错误码 $code）" else "请求失败，请稍后重试"
    }

    fun messageForThrowable(error: Throwable): String = when (error) {
        is SocketTimeoutException -> "请求超时，请检查网络后重试"
        is UnknownHostException -> "无法连接服务器，请检查网络"
        is IOException -> "网络连接失败，请检查网络后重试"
        else -> "操作失败，请稍后重试"
    }
}

