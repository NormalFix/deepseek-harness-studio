package com.dsh.studio;

import com.intellij.openapi.options.Configurable;
import org.jetbrains.annotations.Nls;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * Settings page (Settings → Tools → DeepSeek Harness) for the web UI address,
 * the auto-start switch, and the backend launch paths.
 */
public final class DshSettingsConfigurable implements Configurable {

  private JTextField urlField;
  private JCheckBox autoStartBox;
  private JTextField nodePathField;
  private JTextField serverBinField;

  @Nls(capitalization = Nls.Capitalization.Title)
  @Override
  public String getDisplayName() {
    return "DeepSeek Harness";
  }

  @Override
  public @Nullable JComponent createComponent() {
    urlField = new JTextField();
    autoStartBox = new JCheckBox("打开面板时自动启动后端服务(dsh web)");
    nodePathField = new JTextField();
    serverBinField = new JTextField();

    JPanel panel = new JPanel(new GridBagLayout());
    GridBagConstraints c = new GridBagConstraints();
    c.fill = GridBagConstraints.HORIZONTAL;
    c.weightx = 1.0;
    c.insets = new java.awt.Insets(4, 4, 4, 4);
    c.gridx = 0;
    c.gridy = 0;
    c.gridwidth = 2;
    panel.add(new JLabel("<html><b>DeepSeek Harness 面板</b><br>"
      + "工具窗口内嵌的即为网页版本体,功能与浏览器完全一致。</html>"), c);
    c.gridwidth = 1;
    c.gridy++;
    panel.add(new JLabel("网页地址:"), c);
    c.gridx = 1;
    panel.add(urlField, c);
    c.gridx = 0;
    c.gridy++;
    panel.add(autoStartBox, c);
    c.gridwidth = 2;
    c.gridx = 0;
    c.gridy++;
    panel.add(new JLabel("node 可执行文件(留空自动查找 PATH 与 ~/.nvm):"), c);
    c.gridy++;
    panel.add(nodePathField, c);
    c.gridy++;
    panel.add(new JLabel("dsh 启动脚本(构建产物 bin.js 的绝对路径):"), c);
    c.gridy++;
    panel.add(serverBinField, c);
    c.gridy++;
    c.weighty = 1.0;
    c.anchor = GridBagConstraints.NORTH;
    panel.add(new JLabel(), c);

    reset();
    return panel;
  }

  @Override
  public boolean isModified() {
    DshSettings.State state = DshSettings.getInstance().get();
    return !state.url.equals(urlField.getText().trim())
      || state.autoStart != autoStartBox.isSelected()
      || !state.nodePath.equals(nodePathField.getText().trim())
      || !state.serverBin.equals(serverBinField.getText().trim());
  }

  @Override
  public void apply() {
    DshSettings.State state = DshSettings.getInstance().get();
    state.url = urlField.getText().trim();
    state.autoStart = autoStartBox.isSelected();
    state.nodePath = nodePathField.getText().trim();
    state.serverBin = serverBinField.getText().trim();
  }

  @Override
  public void reset() {
    DshSettings.State state = DshSettings.getInstance().get();
    urlField.setText(state.url);
    autoStartBox.setSelected(state.autoStart);
    nodePathField.setText(state.nodePath);
    serverBinField.setText(state.serverBin);
  }
}
