package com.suyog.jarvislite;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityEvent;

public class JarvisAccessibilityService extends AccessibilityService {
    public static JarvisAccessibilityService instance;

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}
    @Override public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    public boolean nav(String action) {
        if (action.equals("back")) return performGlobalAction(GLOBAL_ACTION_BACK);
        if (action.equals("home")) return performGlobalAction(GLOBAL_ACTION_HOME);
        if (action.equals("notifications")) return performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
        if (action.equals("quick")) return performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS);
        return false;
    }

    public String readScreen() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "स्क्रीन उपलब्ध नहीं है।";
        StringBuilder b = new StringBuilder();
        collect(root, b);
        root.recycle();
        return b.length() == 0 ? "कोई टेक्स्ट नहीं मिला।" : b.toString();
    }

    private void collect(AccessibilityNodeInfo n, StringBuilder b) {
        if (n == null || b.length() > 2500) return;
        CharSequence t = n.getText();
        if (t != null) b.append(t).append(". ");
        for (int i = 0; i < n.getChildCount(); i++) collect(n.getChild(i), b);
    }
}
