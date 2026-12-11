package com.Badnng.moe.baselineprofile;

import androidx.benchmark.macro.CompilationMode;
import androidx.benchmark.macro.StartupMode;
import androidx.benchmark.macro.StartupTimingMetric;
import androidx.benchmark.macro.junit4.MacrobenchmarkRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.Until;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;

import kotlin.Unit;

/**
 * 批次 0A 首份冷启动基线：已完成 OOBE 的 MainActivity，10 次 COLD，取 StartupTimingMetric。
 *
 * <p>应用未调用 reportFullyDrawn()，因此该指标只产出 timeToInitialDisplay（TTID）。
 * CompilationMode.None 表示不做 AOT/JIT 预热，排除首次运行 Profile 安装状态差异。
 */
@RunWith(AndroidJUnit4.class)
public class StartupBaselineTest {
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
    public void coldStartup() {
        benchmarkRule.measureRepeated(
                AppUi.PACKAGE_NAME,
                Collections.singletonList(new StartupTimingMetric()),
                new CompilationMode.None(),
                StartupMode.COLD,
                AppUi.iterations(),
                scope -> {
                    scope.pressHome();
                    return Unit.INSTANCE;
                },
                scope -> {
                    scope.startActivityAndWait();
                    // 等到基准数据卡出现，确保测到的是真实主页而不是 OOBE/空页面。
                    scope.getDevice().wait(
                            Until.hasObject(androidx.test.uiautomator.By.textStartsWith(
                                    AppUi.FIXTURE_GROUP_PREFIX)),
                            10_000);
                    return Unit.INSTANCE;
                });
    }
}
