package com.dsh.studio;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.util.xmlb.XmlSerializerUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Persistent plugin configuration: the web UI address, the auto-start switch,
 * and the paths used to launch the backend server.
 */
@State(name = "DshSettings", storages = @Storage("dsh-settings.xml"))
public final class DshSettings implements PersistentStateComponent<DshSettings.State> {

  public static final class State {
    /** Root URL of the DeepSeek Harness web UI. */
    public String url = "http://127.0.0.1:3080";
    /** Whether opening the tool window starts the backend when it is down. */
    public boolean autoStart = true;
    /** Absolute path to the node executable; empty means auto-discovery. */
    public String nodePath = "";
    /** Absolute path to the dsh launcher entry (built apps/cli/lib/bin.js). */
    public String serverBin = "/home/tl/harness/deepseek-harness/apps/cli/lib/bin.js";
  }

  private State state = new State();

  @Override
  public @Nullable State getState() {
    return state;
  }

  @Override
  public void loadState(@NotNull State value) {
    XmlSerializerUtil.copyBean(value, state);
  }

  public State get() {
    return state;
  }

  public static DshSettings getInstance() {
    return ApplicationManager.getApplication().getService(DshSettings.class);
  }
}
