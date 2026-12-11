package com.Badnng.moe.baselineprofile;

import androidx.benchmark.macro.junit4.BaselineProfileRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import kotlin.Unit;

/**
 * 应用自有 baseline-prof.txt 生成器：覆盖主页列表滚动、组卡片详情、规则页、设置页与关于页。
 * 选择器全部来自源码中的真实文本/内容描述，不依赖 testTag。
 */
@RunWith(AndroidJUnit4.class)
public class BaselineProfileGenerator {
    @Rule
    public final BaselineProfileRule baselineProfileRule = new BaselineProfileRule();

    private UiDevice device;

    @Before
    public void setUp() {
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        AppUi.prepareDevice(device);
        AppUi.grantNotificationPermission(device);
    }

    @Test
    public void generate() {
        baselineProfileRule.collect(
                AppUi.PACKAGE_NAME,
                scope -> {
                    scope.pressHome();
                    scope.startActivityAndWait();
                    UiDevice scopeDevice = scope.getDevice();

                    // 主页：待取列表滚动 + 分组卡片展开。
                    AppUi.waitForHomeList(scopeDevice);
                    AppUi.swipeMainList(scopeDevice, 3, 400L);
                    AppUi.swipeMainList(scopeDevice, 2, 400L);

                    UiObject2 expand = scopeDevice.wait(
                            Until.findObject(By.text(AppUi.EXPAND_DETAILS)), 5_000);
                    if (expand != null) {
                        expand.click();
                        AppUi.sleep(800L);
                        scopeDevice.pressBack();
                        AppUi.sleep(600L);
                    }

                    // 规则页。
                    AppUi.clickText(scopeDevice, AppUi.TAB_RULES);
                    AppUi.sleep(1_000L);
                    scopeDevice.swipe(
                            scopeDevice.getDisplayWidth() / 2,
                            (int) (scopeDevice.getDisplayHeight() * 0.72f),
                            scopeDevice.getDisplayWidth() / 2,
                            (int) (scopeDevice.getDisplayHeight() * 0.28f),
                            12);
                    AppUi.sleep(600L);

                    // 设置页：进入一级设置子页。
                    AppUi.clickText(scopeDevice, AppUi.TAB_SETTINGS);
                    AppUi.waitForText(scopeDevice, AppUi.SETTINGS_ENTRY, 8_000L);
                    AppUi.clickText(scopeDevice, AppUi.SETTINGS_ENTRY);
                    AppUi.sleep(1_000L);
                    scopeDevice.pressBack();
                    AppUi.sleep(600L);

                    // 关于页。
                    AppUi.clickText(scopeDevice, AppUi.TAB_ABOUT);
                    AppUi.sleep(1_200L);

                    // 回到主页，保证 profile 包含主页再次组合。
                    AppUi.clickText(scopeDevice, AppUi.TAB_HOME);
                    AppUi.waitForHomeList(scopeDevice);
                    AppUi.swipeMainList(scopeDevice, 1, 400L);

                    return Unit.INSTANCE;
                });
    }
}
