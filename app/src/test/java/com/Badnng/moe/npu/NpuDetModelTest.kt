package com.Badnng.moe.npu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NpuDetModelTest {
    @Test
    fun v85DevicesShareOneDetectionModel() {
        for (soc in listOf(" sm8950-ab ", "SM8975")) {
            val device = NpuDeviceIdentity(soc, null, "QTI", null, null)
            val arch = requireNotNull(device.supportedSoc?.htpArch)

            assertEquals(85, arch)
            assertEquals("models/npu/ctx/85/det_ctx.onnx", NpuSupport.detCtxRelativePath(arch))
            assertEquals("qnn-runtime/V85/det_ctx.onnx", NpuSupport.detCtxRemotePath(arch))
            assertEquals(4_342_140L, NpuLibLoader.archFileSizes(arch)?.detCtx)
        }
    }

    @Test
    fun v81DistinguishesGen5SocModelsAndUsesSeriesNameForCanoe() {
        val gen5 = requireNotNull(NpuSupport.matchWhitelist("SM8845", "canoe"))
        val eliteGen5 = requireNotNull(NpuSupport.matchWhitelist("SM8850-AB", "canoe"))
        val series = requireNotNull(NpuSupport.matchWhitelist(null, "canoe"))

        assertEquals("骁龙 8 Gen 5", gen5.marketingName)
        assertEquals("骁龙 8 Elite Gen 5", eliteGen5.marketingName)
        assertEquals("骁龙 8 Gen 5 系列", series.marketingName)
        assertEquals(listOf(81, 81, 81), listOf(gen5.htpArch, eliteGen5.htpArch, series.htpArch))
    }

    @Test
    fun anyQualcommDeviceWithSupportedHtpArchCanUseQnn() {
        val mediatek = NpuDeviceIdentity("MT6991", "canoe", "MediaTek", "qcom", null)
        val exynos = NpuDeviceIdentity("Exynos2500", "canoe", "Samsung", null, null)
        val snapdragon7 = NpuDeviceIdentity("SM7675", "pineapple", "Qualcomm", null, null)
        val eliteGen6 = NpuDeviceIdentity("SM8950", null, "QTI", null, null)
        val eliteGen5 = NpuDeviceIdentity("SM8850", "canoe", "Qualcomm", null, null)

        assertNull(NpuSupport.resolveSupportedHtpArch(mediatek, listOf(75)))
        assertNull(NpuSupport.resolveSupportedHtpArch(exynos, listOf(75)))
        assertEquals(75, NpuSupport.resolveSupportedHtpArch(snapdragon7, listOf(75)))
        assertNull(NpuSupport.resolveSupportedHtpArch(snapdragon7, listOf(66)))
        assertEquals(85, NpuSupport.resolveSupportedHtpArch(eliteGen6, emptyList()))
        assertEquals(81, NpuSupport.resolveSupportedHtpArch(eliteGen5, emptyList()))
    }

    @Test
    fun allSupportedArchitecturesUseTheSharedQairt251Runtime() {
        val legacyArch = requireNotNull(NpuSupport.htpArchForSoc("SM8850", "sunrise2"))

        assertEquals("models/npu/ctx/81/det_ctx.onnx", NpuSupport.detCtxRelativePath(legacyArch))
        assertEquals("qnn-runtime/V81/det_ctx.onnx", NpuSupport.detCtxRemotePath(legacyArch))

        for (arch in listOf(68, 69, 73, 75, 79, 81, 85)) {
            val stub = "libQnnHtpV${arch}Stub.so"
            val skel = "libQnnHtpV${arch}Skel.so"
            assertEquals("qnn-runtime/General/libQnnHtp.so", NpuLibLoader.runtimeRemotePath("libQnnHtp.so", arch))
            assertEquals("qnn-runtime/General/libQnnSystem.so", NpuLibLoader.runtimeRemotePath("libQnnSystem.so", arch))
            assertEquals("qnn-runtime/V$arch/$stub", NpuLibLoader.runtimeRemotePath(stub, arch))
            assertEquals("qnn-runtime/V$arch/$skel", NpuLibLoader.runtimeRemotePath(skel, arch))
            assertEquals(4_158_224L, NpuLibLoader.expectedSizeOf("libQnnHtp.so", arch))
            assertEquals(4_125_232L, NpuLibLoader.expectedSizeOf("libQnnSystem.so", arch))
        }
    }
}
