// Asks for a table and draws it as bars. The key s saves the values, so that the next run needs no question.
// Put your API key of automatio.ai in the file automatio-key.txt in the data folder of this sketch.

import automatio.*;

Automatio web;
Table rivers;

void setup() {
  size(720, 400);
  textFont(createFont("SansSerif", 16));
  web = new Automatio(this);
  web.askTable("The six longest rivers of Europe, the longest first", "river", "length in km");
}

// Called once when the answer, or an error, is there.
void automatioAnswer(Automatio web) {
  rivers = web.table();
}

void draw() {
  background(250);
  fill(20);
  if (rivers == null) {
    text(web.busy() ? "Looking on the web ..." : web.error(), 30, 20, width - 60, height - 40);
    return;
  }
  float longest = 1;
  for (TableRow river : rivers.rows()) longest = max(longest, river.getFloat(1));
  for (int i = 0; i < rivers.getRowCount(); i++) {
    TableRow river = rivers.getRow(i);
    float y = 30 + i * 58;
    fill(40, 110, 180);
    rect(150, y, map(river.getFloat(1), 0, longest, 0, width - 280), 36);
    fill(20);
    text(river.getString(0), 20, y + 24);
    text(nf(river.getFloat(1), 0, 0) + " km", 160 + map(river.getFloat(1), 0, longest, 0, width - 280), y + 24);
  }
}

void keyPressed() {
  if (key == 's' && rivers != null) saveTable(rivers, "data/rivers.csv");
}
