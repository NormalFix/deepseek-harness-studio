package com.dsh.studio;

import com.intellij.ide.BrowserUtil;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBPanel;
import com.intellij.ui.jcef.JBCefBrowser;
import com.intellij.ui.jcef.JBCefBrowserBuilder;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.UIUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.*;

/**
 * Tool window that hosts the DeepSeek Harness web UI in a JCEF browser and
 * drives the backend server through {@link DshServerManager}.
 */
public final class DshToolWindowFactory implements ToolWindowFactory, DumbAware {

  @Override
  public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
    DshPanel panel = new DshPanel();
    Disposer.register(toolWindow.getDisposable(), panel);
    panel.init();
    toolWindow.getContentManager().addContent(
      toolWindow.getContentManager().getFactory().createContent(panel.getComponent(), null, false));
  }

  /** Panel body: toolbar (status + actions) above the embedded browser. */
  private static final class DshPanel implements Disposable {

    private final JBPanel<JBPanel<?>> root = new JBPanel<>(new BorderLayout());
    private final JPanel center = new JPanel(new BorderLayout());
    private final JBLabel statusLabel = new JBLabel();
    private final JButton reloadButton = new JButton("刷新");
    private final JButton startStopButton = new JButton();
    private final JButton openExternalButton = new JButton("浏览器打开");
    private JBCefBrowser browser;

    @Override
    public void dispose() {
      if (browser != null) Disposer.dispose(browser);
      browser = null;
    }

    void init() {
      DshServerManager manager = DshServerManager.getInstance();

      JPanel bar = new JPanel(new BorderLayout());
      JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, JBUI.scale(6), JBUI.scale(2)));
      actions.add(reloadButton);
      actions.add(startStopButton);
      actions.add(openExternalButton);
      bar.add(actions, BorderLayout.WEST);
      JPanel statusArea = new JPanel(new FlowLayout(FlowLayout.RIGHT, JBUI.scale(10), JBUI.scale(6)));
      statusArea.add(statusLabel);
      bar.add(statusArea, BorderLayout.EAST);

      reloadButton.setEnabled(false);
      startStopButton.setEnabled(false);
      reloadButton.addActionListener(event -> {
        if (browser != null) browser.getCefBrowser().reload();
        else loadBrowser();
      });
      startStopButton.addActionListener(event -> toggleServer());
      openExternalButton.addActionListener(event -> BrowserUtil.open(DshSettings.getInstance().get().url));

      root.add(bar, BorderLayout.NORTH);
      root.add(center, BorderLayout.CENTER);
      manager.addListener((status, detail) ->
        SwingUtilities.invokeLater(() -> updateStatus(status, detail)));
      updateStatus(manager.status(), manager.detail());
      if (manager.isUp()) loadBrowser();
      else if (DshSettings.getInstance().get().autoStart) manager.start();
    }

    @NotNull
    JComponent getComponent() {
      return root;
    }

    private void toggleServer() {
      DshServerManager manager = DshServerManager.getInstance();
      switch (manager.status()) {
        case UP:
        case STARTING:
          manager.stop();
          break;
        case DOWN:
        case FAILED:
        default:
          manager.start();
          break;
      }
    }

    private void updateStatus(@NotNull DshServerManager.Status status, @Nullable String detail) {
      switch (status) {
        case UP:
          if (DshServerManager.getInstance().ownsProcess()) {
            statusLabel.setText("DeepSeek Harness 运行中(插件托管)");
            startStopButton.setText("停止服务");
            startStopButton.setEnabled(true);
          } else {
            statusLabel.setText("DeepSeek Harness 运行中(外部启动)");
            startStopButton.setText("已在运行");
            startStopButton.setEnabled(false);
          }
          statusLabel.setForeground(UIUtil.getLabelForeground());
          reloadButton.setEnabled(true);
          loadBrowser();
          break;
        case STARTING:
          statusLabel.setText("正在启动后端服务…");
          startStopButton.setText("停止服务");
          startStopButton.setEnabled(true);
          reloadButton.setEnabled(false);
          break;
        case DOWN:
          statusLabel.setText("服务未运行");
          startStopButton.setText("启动服务");
          startStopButton.setEnabled(true);
          reloadButton.setEnabled(false);
          break;
        case FAILED:
        default:
          statusLabel.setText("启动失败");
          startStopButton.setText("重试启动");
          startStopButton.setEnabled(true);
          reloadButton.setEnabled(false);
          showMessage("无法连接 DeepSeek Harness。\n\n" + (detail == null ? "" : detail + "\n\n")
            + "请检查设置(设置 → 工具 → DeepSeek Harness)中的路径与地址,"
            + "或在终端手动运行 dsh web 后点击“启动服务”。");
          break;
      }
    }

    private void loadBrowser() {
      if (browser != null) return;
      String url = DshSettings.getInstance().get().url;
      try {
        browser = new JBCefBrowserBuilder().setUrl(url).build();
        Disposer.register(this, browser);
        center.removeAll();
        center.add(browser.getComponent(), BorderLayout.CENTER);
        center.revalidate();
        center.repaint();
      } catch (Throwable error) {
        showMessage("JCEF 浏览器初始化失败: " + error.getMessage());
      }
    }

    private void showMessage(@NotNull String message) {
      JTextArea area = new JTextArea(message);
      area.setEditable(false);
      area.setOpaque(false);
      area.setBorder(JBUI.Borders.empty(16));
      center.removeAll();
      center.add(area, BorderLayout.NORTH);
      center.revalidate();
      center.repaint();
    }
  }
}
