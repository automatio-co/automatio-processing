# Automatio for Processing

Asks a question on the web from a sketch and returns text, or a `Table` to draw.

A large language model at [automatio.ai](https://automatio.ai) searches the web and writes the answer. It can be wrong: look at a value before you build a piece on it.

```java
import automatio.*;

Automatio web;
Table rivers;

void setup() {
  size(720, 400);
  web = new Automatio(this);
  web.askTable("The six longest rivers of Europe, the longest first", "river", "length in km");
}

// Called once when the answer, or an error, is there.
void automatioAnswer(Automatio web) {
  rivers = web.table();
}
```
