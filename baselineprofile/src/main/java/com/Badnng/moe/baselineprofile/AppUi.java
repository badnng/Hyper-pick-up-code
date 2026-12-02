package com.Badnng.moe.baselineprofile;

import static org.junit.Assert.assertTrue;

import androidx.test.uiautomator.By;
import androidx.test.uiautomator.Direction;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import java.util.List;

/**
 * 基于应用真实语义节点的 UiAutomator 操作封装。
 *
 * <p>主页由 MiuixHomeScreen 的 HorizontalPager 承载，Pager 本身也是 scrollable；
 * MiuixCaptureScreen 的 LazyColumn 是 Pager 的后代，且两者 bounds 完全相同。
 * 因此不能直接取 findObjects(By.scrollable(true)) 的第一个，必须取层级最深者。
 */
final class AppUi {
    static final String PACKAGE_NAME = "com.Badnng.moe";

    // 数据种子 BenchmarkDataFixtureTest 生成的组名前缀；主页 LazyColumn 首个卡片即基准分组。
    static final String FIXTURE_GROUP_PREFIX = "性能基线分组";
    static final String EXPAND_DETAILS = "展开查看详情";
    static final String TAB_HOME = "主页";
    static final String TAB_RULES = "规则";
    static final String TAB_SETTINGS = "设置";
    static final String TAB_ABOUT = "关于";
    static final String SETTINGS_ENTRY = "偏好设置";

    private AppUi() {
    }

    /**
     * 正式采集固定 10 次；仅 dry-run 时通过 instrumentation 参数 benchmarkIterations=1 降载。
     */
    static int iterations() {
        String value = androidx.test.platform.app.InstrumentationRegistry.getArguments()
                .getString("benchmarkIterations");
        if (value == null || value.isEmpty()) {
            return 10;
        }
        return Integer.parseInt(value);
    }

    static void prepareDevice(UiDevice device) {
        // 固定 120Hz，避免不同 iteration 落入 60/90Hz 的 VRR 档位。
        shell(device, "settings put system peak_refresh_rate 120");
        shell(device, "settings put system min_refresh_rate 120");
        shell(device, "svc power stayon true");
        shell(device, "settings put system screen_off_timeout 2147483647");
        shell(device, "input keyevent KEYCODE_WAKEUP");
        shell(device, "wm dismiss-keyguard");
    }

    static void grantNotificationPermission(UiDevice device) {
        // 已授权时 pm grant 返回 0；不会弹出系统权限对话框干扰测量。
        shell(device, "pm grant " + PACKAGE_NAME + " android.permission.POST_NOTIFICATIONS");
    }

    private static void shell(UiDevice device, String command) {
        try {
            device.executeShellCommand(command);
        } catch (java.io.IOException e) {
            throw new AssertionError("执行 shell 命令失败: " + command, e);
        }
    }

    static UiObject2 waitForHomeList(UiDevice device) {
        assertTrue(
                "主页基准列表未在 15s 内出现",
                device.wait(Until.hasObject(By.textStartsWith(FIXTURE_GROUP_PREFIX)), 15_000));
        return mainList(device);
    }

    static UiObject2 mainList(UiDevice device) {
        List<UiObject2> scrollables = device.findObjects(By.scrollable(true));
        UiObject2 deepest = null;
        int deepestDepth = -1;
        for (UiObject2 node : scrollables) {
            int depth = depthOf(node);
            if (depth > deepestDepth) {
                deepest = node;
                deepestDepth = depth;
            }
        }
        if (deepest == null) {
            throw new AssertionError("主页找不到可滚动的主列表节点");
        }
        return deepest;
    }

    static void flingMainList(UiDevice device, Direction direction, int times, long settleMs) {
        UiObject2 list = mainList(device);
        for (int i = 0; i < times; i++) {
            try {
                list.fling(direction);
            } catch (RuntimeException ignored) {
                // 到达列表边界时 fling 会失败；基准交互继续，避免测试中断。
            }
            sleep(settleMs);
        }
    }

    /**
     * 真实纵向滑动。UiObject2.fling 走无障碍滚动动作，Compose 可能直接跳转而几乎不出帧；
     * 帧率采集必须用注入式触摸滑动。
     */
    static void swipeMainList(UiDevice device, int times, long settleMs) {
        int x = device.getDisplayWidth() / 2;
        int startY = (int) (device.getDisplayHeight() * 0.72f);
        int endY = (int) (device.getDisplayHeight() * 0.28f);
        for (int i = 0; i < times; i++) {
            try {
                device.swipe(x, startY, x, endY, 60);
            } catch (Exception ignored) {
                // 注入失败时继续，避免中断整轮采集。
            }
            sleep(settleMs);
        }
    }

    static void clickText(UiDevice device, String text) {
        UiObject2 node = device.wait(Until.findObject(By.text(text)), 5_000);
        if (node == null) {
            throw new AssertionError("找不到文本节点: " + text);
        }
        node.click();
        sleep(500);
    }

    static void clickTextStartsWith(UiDevice device, String prefix) {
        UiObject2 node = device.wait(Until.findObject(By.textStartsWith(prefix)), 5_000);
        if (node == null) {
            throw new AssertionError("找不到文本节点前缀: " + prefix);
        }
        node.click();
        sleep(500);
    }

    static void waitForText(UiDevice device, String text, long timeoutMs) {
        assertTrue(
                "文本未在 " + timeoutMs + "ms 内出现: " + text,
                device.wait(Until.hasObject(By.text(text)), timeoutMs));
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static int depthOf(UiObject2 node) {
        int depth = 0;
        UiObject2 parent = node.getParent();
        while (parent != null) {
            depth++;
            parent = parent.getParent();
        }
        return depth;
    }
}
