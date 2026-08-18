package com.dsh.studio;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.Service;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Owns the lifecycle of the `dsh web` backend process: reachability checks,
 * start with node discovery, readiness polling, and shutdown.
 */
@Service(Service.Level.APP)
public final class DshServerManager {

  public enum Status { DOWN, STARTING, UP, FAILED }

  public interface StatusListener {
    void statusChanged(@NotNull Status status, @Nullable String detail);
  }

  private final List<StatusListener> listeners = new CopyOnWriteArrayList<>();
  private final AtomicBoolean startInFlight = new AtomicBoolean(false);
  private Process process;
  private volatile Status status = Status.DOWN;
  private volatile String detail;

  public static DshServerManager getInstance() {
    return ApplicationManager.getApplication().getService(DshServerManager.class);
  }

  public @NotNull Status status() {
    return status;
  }

  public @Nullable String detail() {
    return detail;
  }

  public void addListener(@NotNull StatusListener listener) {
    listeners.add(listener);
  }

  public void removeListener(@NotNull StatusListener listener) {
    listeners.remove(listener);
  }

  private void setStatus(@NotNull Status next, @Nullable String message) {
    status = next;
    detail = message;
    for (StatusListener listener : listeners) {
      listener.statusChanged(next, message);
    }
  }

  /** Any HTTP answer (including 404) means the server is listening. */
  public boolean isUp() {
    String root = DshSettings.getInstance().get().url;
    try {
      HttpURLConnection connection = (HttpURLConnection) new URL(root).openConnection();
      connection.setConnectTimeout(1200);
      connection.setReadTimeout(1200);
      connection.setRequestMethod("GET");
      connection.getResponseCode();
      return true;
    } catch (IOException ignored) {
      return false;
    }
  }

  /** Start the backend unless it is already running or a start is in flight. */
  public synchronized void start() {
    if (process != null && process.isAlive()) {
      setStatus(Status.UP, null);
      return;
    }
    // A server this plugin did not spawn (e.g. one started in a terminal) is
    // adopted as-is: report UP without racing it on the port.
    if (isUp()) {
      setStatus(Status.UP, null);
      return;
    }
    if (!startInFlight.compareAndSet(false, true)) return;
    DshSettings.State settings = DshSettings.getInstance().get();

    String node = findNode();
    if (node == null) {
      setStatus(Status.FAILED, "未找到 node 可执行文件;请在设置(设置 → 工具 → DeepSeek Harness)里填写 nodePath");
      startInFlight.set(false);
      return;
    }
    File binFile = new File(settings.serverBin);
    if (!binFile.isFile()) {
      setStatus(Status.FAILED, "找不到 dsh 启动脚本: " + settings.serverBin);
      startInFlight.set(false);
      return;
    }

    List<String> command = List.of(node, settings.serverBin, "web", "--port", portOf(settings.url));
    try {
      File logFile = new File(System.getProperty("user.home"), ".dsh/studio-web.log");
      File parent = logFile.getParentFile();
      if (parent != null) parent.mkdirs();
      ProcessBuilder builder = new ProcessBuilder(command);
      builder.redirectErrorStream(true);
      builder.redirectOutput(ProcessBuilder.Redirect.appendTo(logFile));
      process = builder.start();
    } catch (IOException error) {
      setStatus(Status.FAILED, "启动失败: " + error.getMessage());
      startInFlight.set(false);
      return;
    }

    setStatus(Status.STARTING, null);
    Thread waiter = new Thread(() -> {
      long deadline = System.currentTimeMillis() + 45_000;
      while (System.currentTimeMillis() < deadline) {
        if (!process.isAlive()) {
          setStatus(Status.FAILED, "dsh web 进程已退出,查看 ~/.dsh/studio-web.log");
          startInFlight.set(false);
          return;
        }
        if (isUp()) {
          setStatus(Status.UP, null);
          startInFlight.set(false);
          return;
        }
        try {
          Thread.sleep(400);
        } catch (InterruptedException interrupted) {
          Thread.currentThread().interrupt();
          break;
        }
      }
      setStatus(Status.FAILED, "等待 dsh web 就绪超时(45s)");
      startInFlight.set(false);
    }, "dsh-web-wait");
    waiter.setDaemon(true);
    waiter.start();
  }

  /** Whether the live backend was spawned by this plugin (stop is then safe). */
  public synchronized boolean ownsProcess() {
    return process != null && process.isAlive();
  }

  /** Stop a backend this plugin started; leaves externally started servers alone. */
  public synchronized void stop() {
    Process running = process;
    process = null;
    if (running == null || !running.isAlive()) {
      // Nothing we own is running; an external server (if any) is left alone.
      setStatus(isUp() ? Status.UP : Status.DOWN, null);
      return;
    }
    running.destroy();
    try {
      if (!running.waitFor(3, TimeUnit.SECONDS)) running.destroyForcibly();
    } catch (InterruptedException interrupted) {
      running.destroyForcibly();
      Thread.currentThread().interrupt();
    }
    setStatus(Status.DOWN, null);
  }

  /** Parse the port from the configured root URL; 3080 when absent. */
  private static String portOf(String url) {
    try {
      int port = URI.create(url).getPort();
      return port <= 0 ? "3080" : Integer.toString(port);
    } catch (IllegalArgumentException ignored) {
      return "3080";
    }
  }

  /**
   * Resolve a runnable node binary: the configured path first, then PATH,
   * then the newest version under ~/.nvm/versions/node.
   */
  private static @Nullable String findNode() {
    String explicit = DshSettings.getInstance().get().nodePath;
    if (explicit != null && !explicit.isBlank()) {
      File candidate = new File(explicit);
      if (candidate.canExecute()) return explicit;
    }
    String fromPath = resolveOnPath("node");
    if (fromPath != null) return fromPath;
    Path nvmRoot = Paths.get(System.getProperty("user.home"), ".nvm", "versions", "node");
    if (Files.isDirectory(nvmRoot)) {
      try (var versions = Files.list(nvmRoot)) {
        return versions
          .filter(Files::isDirectory)
          .map(version -> version.resolve("bin").resolve("node"))
          .filter(Files::isExecutable)
          .max(Comparator.naturalOrder())
          .map(Path::toString)
          .orElse(null);
      } catch (IOException ignored) {
        // Fall through to the final null.
      }
    }
    return null;
  }

  private static @Nullable String resolveOnPath(String name) {
    String path = System.getenv("PATH");
    if (path == null) return null;
    for (String directory : path.split(File.pathSeparator)) {
      File candidate = new File(directory, name);
      if (candidate.canExecute()) return candidate.getAbsolutePath();
    }
    return null;
  }
}
