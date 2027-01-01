package automatio;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import processing.core.PApplet;
import processing.data.JSONArray;
import processing.data.JSONObject;
import processing.data.Table;
import processing.data.TableRow;

/**
 * Asks questions on the web from a sketch. A large language model at automatio.ai searches the web and writes the
 * answer, usually in less than a minute. It can be wrong.
 *
 * <p>{@link #ask} and {@link #askTable} return at once and the sketch keeps drawing. When the answer is there, the
 * library calls <code>automatioAnswer(Automatio web)</code> in your sketch, if it has one. Without it, look at
 * {@link #ready} in <code>draw()</code>.
 *
 * <p>Every answer uses credits of your Automatio account, so one sketch asks 20 questions at most until it is started
 * again, see {@link #maxQuestions}.
 */
public final class Automatio {
  /** The version of this library. */
  public static final String VERSION = "1.0.0";

  private static final int POLL_MS = 4000;
  private static final int WAIT_MS = 300000;

  private final PApplet sketch;
  private final String key;
  private final Method event;
  private String server = "https://automatio.ai";
  private int questions, maxQuestions = 20;

  private volatile boolean busy, arrived, stopped;
  private volatile String text = "", error = "";
  private volatile Table table;
  private volatile int credits;

  /**
   * Reads the API key from the file <code>automatio-key.txt</code> in the data folder of the sketch, or from the
   * environment variable AUTOMATIO_API_KEY. Take the file out before you share the sketch.
   *
   * @param sketch write <code>this</code>
   */
  public Automatio(PApplet sketch) {
    this(sketch, null);
  }

  /**
   * @param sketch write <code>this</code>
   * @param key an API key of automatio.ai that may run the agent
   */
  public Automatio(PApplet sketch, String key) {
    this.sketch = sketch;
    this.key = key != null ? key.trim() : findKey(sketch);
    Method found = null;
    try {
      found = sketch.getClass().getMethod("automatioAnswer", Automatio.class);
    } catch (NoSuchMethodException none) {
      // The sketch looks at ready() instead.
    }
    event = found;
    sketch.registerMethod("pre", this);
    sketch.registerMethod("dispose", this);
  }

  private static String findKey(PApplet sketch) {
    File file = sketch.dataFile("automatio-key.txt");
    String[] lines = file.isFile() ? PApplet.loadStrings(file) : null;
    if (lines != null) {
      for (String line : lines) {
        if (!line.trim().isEmpty()) return line.trim();
      }
    }
    String value = System.getenv("AUTOMATIO_API_KEY");
    return value == null ? "" : value.trim();
  }

  /**
   * Asks a question. The answer comes as text, see {@link #text}.
   *
   * @return false when it was not sent: {@link #error} says why
   */
  public boolean ask(String question) {
    return begin(question, question + "\n\nAnswer in the language of the question, in plain text without Markdown, in at"
        + " most 600 characters.", null);
  }

  /**
   * Asks for values. The answer comes as a table with these columns, see {@link #table}. A value that was not found is
   * empty; in a number column, <code>getFloat()</code> then returns NaN.
   *
   * @param question what the rows are, for example "the five longest rivers of Europe"
   * @param columns the names of the columns, for example "river", "length in km"
   * @return false when it was not sent: {@link #error} says why
   */
  public boolean askTable(String question, String... columns) {
    if (columns.length == 0) return refuse("askTable() needs at least one column");
    JSONArray names = new JSONArray();
    for (String column : columns) names.append(column);
    return begin(question, question + "\n\nAnswer with one JSON array and nothing else: no Markdown, no text around it. Each"
        + " row is an array of " + columns.length + " values in the order of these columns: " + names.format(-1)
        + ". Write numbers as JSON numbers without units or separators for thousands. Write null for a value you did not"
        + " find, never a guess. At most 100 rows.", columns);
  }

  private synchronized boolean begin(String question, String goal, String[] columns) {
    if (busy) return false;
    if (question == null || question.trim().isEmpty()) return refuse("the question is empty");
    if (key.isEmpty()) return refuse("no API key: put it in data/automatio-key.txt");
    if (questions >= maxQuestions) return refuse("no more questions until the sketch is started again, see maxQuestions()");
    questions++;
    text = error = "";
    table = null;
    credits = 0;
    arrived = false;
    busy = true;
    Thread thread = new Thread(() -> work(goal, columns), "automatio");
    thread.setDaemon(true);
    thread.start();
    return true;
  }

  private boolean refuse(String why) {
    error = why;
    PApplet.println("Automatio: " + why);
    return false;
  }

  private void work(String goal, String[] columns) {
    try {
      JSONObject body = new JSONObject();
      body.setString("goal", goal);
      body.setString("idempotencyKey", "processing-" + UUID.randomUUID());
      String job = send("POST", "/agent", body).getString("jobId");
      long since = System.currentTimeMillis();
      int misses = 0;
      for (;;) {
        Thread.sleep(POLL_MS);
        if (stopped) return;
        if (System.currentTimeMillis() - since > WAIT_MS) throw new IOException("no answer after five minutes");
        JSONObject reply;
        try {
          reply = send("GET", "/agent/" + job, null);
          misses = 0;
        } catch (Later later) {
          if (++misses >= 5) throw later;
          continue;
        }
        String state = reply.getString("status", "");
        if (state.equals("running")) continue;
        credits = reply.getInt("creditsSpent", 0);
        String result = reply.isNull("result") ? "" : reply.getString("result", "");
        if (!state.equals("completed") || result.isEmpty()) throw new IOException("no answer, the run ended as " + state);
        if (columns != null) table = read(result, columns);
        text = result;
        break;
      }
    } catch (InterruptedException end) {
      return;
    } catch (IOException | RuntimeException problem) {
      error = problem instanceof IOException ? problem.getMessage() : "an answer that cannot be read";
      PApplet.println("Automatio: " + error);
    }
    arrived = true;
    busy = false;
  }

  /** A fault that may be gone at the next try. */
  private static class Later extends IOException {
    private static final long serialVersionUID = 1;

    Later(String message) {
      super(message);
    }
  }

  private JSONObject send(String method, String path, JSONObject body) throws IOException {
    int status;
    String answer;
    try {
      HttpURLConnection call = (HttpURLConnection) new URL(server + "/api/v1" + path).openConnection();
      call.setRequestMethod(method);
      call.setConnectTimeout(15000);
      call.setReadTimeout(30000);
      call.setInstanceFollowRedirects(false);
      call.setRequestProperty("Authorization", "Bearer " + key);
      call.setRequestProperty("User-Agent", "automatio-processing/" + VERSION);
      call.setRequestProperty("Accept", "application/json");
      if (body != null) {
        call.setDoOutput(true);
        call.setRequestProperty("Content-Type", "application/json");
        try (OutputStream out = call.getOutputStream()) {
          out.write(body.format(-1).getBytes(StandardCharsets.UTF_8));
        }
      }
      status = call.getResponseCode();
      try (InputStream in = status < 400 ? call.getInputStream() : call.getErrorStream()) {
        answer = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
      }
    } catch (IOException problem) {
      throw new Later("no connection to automatio.ai");
    }
    if (status == 401 || status == 403) throw new IOException("the API key was refused");
    if (status == 402) throw new IOException("the Automatio account has no credits left");
    if (status == 429) throw new Later("too many requests, try again later");
    if (status >= 300) throw new Later("automatio.ai answered with " + status);
    return JSONObject.parse(answer);
  }

  private static Table read(String result, String[] columns) throws IOException {
    int from = result.indexOf('['), to = result.lastIndexOf(']');
    JSONArray rows;
    try {
      rows = JSONArray.parse(result.substring(from, to + 1));
    } catch (RuntimeException problem) {
      rows = null;
    }
    if (rows == null) throw new IOException("the answer is not a table: " + result.substring(0, Math.min(result.length(), 200)));
    Table table = new Table();
    for (String column : columns) table.addColumn(column);
    for (int i = 0; i < rows.size(); i++) {
      if (!(rows.get(i) instanceof JSONArray)) throw new IOException("the answer is not a table");
      JSONArray values = (JSONArray) rows.get(i);
      TableRow row = table.addRow();
      for (int c = 0; c < columns.length && c < values.size(); c++) {
        if (!values.isNull(c)) row.setString(c, String.valueOf(values.get(c)));
      }
    }
    return table;
  }

  /** Called by Processing before each frame: hands the answer to the sketch in its own thread. */
  public void pre() {
    if (!arrived || event == null) return;
    arrived = false;
    try {
      event.invoke(sketch, this);
    } catch (InvocationTargetException problem) {
      throw new RuntimeException("automatioAnswer() failed", problem.getCause());
    } catch (IllegalAccessException problem) {
      throw new RuntimeException(problem);
    }
  }

  /** Called by Processing when the sketch ends. */
  public void dispose() {
    stopped = true;
  }

  /** True while a question is on its way. */
  public boolean busy() {
    return busy;
  }

  /** True when the last question was answered. */
  public boolean ready() {
    return !busy && !text.isEmpty();
  }

  /** The last answer as text, empty until it is there. */
  public String text() {
    return text;
  }

  /** The last answer as a table, null until it is there. */
  public Table table() {
    return table;
  }

  /** Why there is no answer, empty when all is well. */
  public String error() {
    return error;
  }

  /** What the last answer cost, in credits. */
  public int credits() {
    return credits;
  }

  /** The questions one run of the sketch may ask, 20 unless you change it. It protects the account from a question in draw(). */
  public void maxQuestions(int questions) {
    maxQuestions = questions;
  }

  /** Another address in place of https://automatio.ai, for tests. */
  public void server(String address) {
    server = address;
  }
}
