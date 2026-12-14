package com.echinese.core.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * 数据层默认后台调度器。
 *
 * commonMain 没有 Dispatchers.IO，默认用 Dispatchers.Default（同样是后台线程，不阻塞主线程）；
 * Android 壳通过 AppGraph 的 ioDispatcher 参数注入 Dispatchers.IO。单测注入 StandardTestDispatcher。
 */
fun dataIoDispatcher(): CoroutineDispatcher = Dispatchers.Default
