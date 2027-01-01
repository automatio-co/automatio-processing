// Works the library in the real Processing and prints one line for each check.
import automatio.*;

Automatio web;
int step = -1, failed = 0, frames = 0, calls = 0;
String thread;
String[] steps = {"ask", "table", "SHAKY", "ENDS", "EMPTY", "LOST", "NOTABLE"};

void setup() {
  size(720, 400);
  textFont(createFont("SansSerif", 16));
  thread = Thread.currentThread().getName();
  web = new Automatio(this);
  web.server("http://127.0.0.1:9000");
  check("nothing is there before the first question", !web.busy() && !web.ready() && web.table() == null);
  check("an empty question is refused", !web.ask(" ") && web.error().equals("the question is empty"));
  next();
}

void next() {
  step++;
  frames = 0;
  if (step == 0) check("a question is sent", web.ask("What is \"new\" in K\u00f6ln?\n\\ now") && web.busy() && !web.ask("TWICE"));
  else if (step == 1) web.askTable("The six longest rivers of Europe", "river", "length in km");
  else if (step == 6) web.askTable("NOTABLE", "a");
  else if (step < 7) web.ask(steps[step]);
  else end();
}

void automatioAnswer(Automatio web) {
  calls++;
  if (step == 0) {
    check("the answer comes as text", web.text().equals("Caf\u00e9 \"Zur Br\u00fccke\"\nopens at 9 \u20ac.") && web.ready() && web.credits() == 57);
    check("the sketch kept drawing", frames > 100);
    check("the answer comes in the thread of the sketch", Thread.currentThread().getName().equals(thread));
  }
  if (step == 1) {
    Table t = web.table();
    check("a table with its columns", t != null && t.getRowCount() == 6 && t.getColumnCount() == 2);
    check("numbers and names", t.getRow(1).getString("river").equals("Danube") && t.getRow(1).getFloat("length in km") == 2850);
    check("a value not found is empty", t.getRow(5).getString(0).equals("Caf\u00e9") && Float.isNaN(t.getRow(5).getFloat(1)));
  }
  if (step == 2) check("one lost poll does no harm", web.ready());
  if (step == 3) check("a run that fails", web.error().equals("no answer, the run ended as failed") && !web.ready());
  if (step == 4) check("no credits", web.error().equals("the Automatio account has no credits left"));
  if (step == 5) check("a server that breaks", web.error().equals("automatio.ai answered with 502"));
  if (step == 6) check("no table", web.error().startsWith("the answer is not a table: I found nothing") && web.table() == null);
  next();
}

void end() {
  check("one call for each question", calls == 7);
  web.maxQuestions(7);
  check("the limit of questions", !web.ask("OVER") && web.error().startsWith("no more questions"));
  Automatio real = new Automatio(this, "not-a-key");
  real.ask("KEY");
  while (real.busy()) delay(100);
  check("the real server refuses a wrong key", real.error().equals("the API key was refused"));
  println(failed == 0 ? "DONE: all passed" : "DONE: " + failed + " failed");
  exit();
}

void check(String name, boolean good) {
  if (!good) failed++;
  println((good ? "ok    " : "FAIL  ") + name + (good ? "" : "   saw: " + web.text() + "|" + web.error()));
}

void draw() {
  frames++;
  background(250);
  if (frameCount > 60 * 150) { println("DONE: it took too long at step " + step); exit(); }
}
