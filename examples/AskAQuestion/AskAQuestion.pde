// Asks one question and shows the answer. Click to ask again.
// Put your API key of automatio.ai in the file automatio-key.txt in the data folder of this sketch.

import automatio.*;

Automatio web;

void setup() {
  size(640, 360);
  textFont(createFont("SansSerif", 20));
  web = new Automatio(this);
  ask();
}

void ask() {
  web.ask("What happened on this day, " + day() + "." + month() + "., in the history of computer art? Name one event.");
}

void draw() {
  background(250);
  fill(20);
  if (web.busy()) {
    text("Looking on the web ...", 30, 40);
    arc(50, 90, 30, 30, frameCount * 0.05, frameCount * 0.05 + PI);
  } else if (web.ready()) {
    text(web.text(), 30, 20, width - 60, height - 40);
  } else {
    text(web.error(), 30, 20, width - 60, height - 40);
  }
}

void mousePressed() {
  ask();
}
