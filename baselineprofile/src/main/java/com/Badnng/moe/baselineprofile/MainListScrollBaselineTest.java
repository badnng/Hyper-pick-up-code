package com.Badnng.moe.baselineprofile;

import androidx.benchmark.macro.CompilationMode;
import androidx.benchmark.macro.FrameTimingMetric;
import androidx.benchmark.macro.StartupMode;
import androidx.benchmark.macro.junit4.MacrobenchmarkRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;

import kotlin.Unit;

/**
 * 批次 0A 首份主列表滚动基线：每次 iteration 冷启动到已完成 OOBE 的主页，等基准组卡片
 * 出现后，用注入式触摸连续向上滑动 4 次。FrameTimingMetric 同时覆盖冷启动首帧、
 * 主列表首次组合与连续滑动（对应 §10.2 场景③）。
 *
 * <p>主页首个 scrollable 是 HorizontalPager；AppUi.waitForHomeList 用基准组文案等待，
 * AppUi.swipeMainList 直接对屏幕注入纵向触摸，避开 Pager 的横向滚动语义。
 */
@RunWith(AndroidJUnit4.class)
public class MainListScrollBaselineTest {
    private static final int FLINGS_PER_ITERATION = 4;
    private static final long FLING_SETTLE_MS = 600L;

    @Rule
    public final MacrobenchmarkRule benchmarkRule = new MacrobenchmarkRule();

    private UiDevice device;

    @Before
    public void setUp() {
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        AppUi.prepareDevice(device);
        AppUi.grantNotificationPermission(device);
    }

    @Test
    public void scrollMainList() {
        benchmarkRule.measureRepeated(
                AppUi.PACKAGE_NAME,
                Collections.singletonList(new FrameTimingMetric()),
                new CompilationMode.None(),
                StartupMode.COLD,
                AppUi.iterations(),
                scope -> {
                    scope.pressHome();
                    return Unit.INSTANCE;
                },
                scope -> {
                    scope.startActivityAndWait();
                    UiDevice scopeDevice = scope.getDevice();
                    AppUi.waitForHomeList(scopeDevice);
                    // 冷启动后的首次列表组合与连续滑动都计入 FrameTiming（对应 §10.2 场景③）。
                    AppUi.swipeMainList(scopeDevice, FLINGS_PER_ITERATION, FLING_SETTLE_MS);
                    return Unit.INSTANCE;
                });
    }
}
