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

With the example *BarsFromTheWeb*, this drew on 1 January 2027, after 56 seconds and for 51 credits:

![Six bars: Volga 3530 km, Danube 2850 km, Ural 2428 km, Dnieper 2290 km, Don 1870 km, Pechora 1809 km](docs/rivers.png)

## Set up

1. In Processing 4, open **Sketch**, **Import Library**, **Manage Libraries** and install **Automatio**. Or unpack [Automatio.zip](https://github.com/automatio-co/automatio-processing/releases/latest/download/Automatio.zip) into the folder `libraries` of your sketchbook.
2. Make an API key at automatio.ai under **Integrations**, **API keys**, and switch on agent runs for it. It is free to start: 1,000 credits, no card. Paid plans start at $18 a month.
3. Put the key in the file `data/automatio-key.txt` of your sketch, or in the environment variable `AUTOMATIO_API_KEY`. Take the file out before you share or export the sketch: whoever has the key can spend your credits.

## Functions

| | |
| --- | --- |
| `ask(question)` | asks for a text of at most 600 characters |
| `askTable(question, columns...)` | asks for values, one row for each thing, in the columns you name |
| `automatioAnswer(Automatio web)` | write this function in your sketch and it is called once when the answer, or an error, is there |
| `busy()`, `ready()` | the same without that function, for `draw()` |
| `text()`, `table()` | the answer |
| `error()` | why there is none, otherwise empty |
| `credits()` | what the last answer cost |
| `maxQuestions(20)` | questions allowed until the sketch is started again |

The functions return at once, so the sketch keeps drawing. An answer usually takes less than a minute and at most five. A value that was not found is an empty cell, and `getFloat()` then returns `NaN`.

Every answer uses credits. Ask in `setup()` or on a key press, never in `draw()`; if you do, the library stops after 20 questions. Once you have values you like, save them with `saveTable()` and work from the file.

Your question and your key go to automatio.ai, nothing else from the sketch.

## Tested

The [CI](.github/workflows/ci.yml) builds the library, runs a [test sketch](test/TestSketch/TestSketch.pde) and both examples in Processing 4.5.8 on Linux, and checks that the real server refuses a wrong key. The library is plain Java without native code, but nobody has run it on Windows or macOS yet. To build it yourself: `bash build.sh path/to/core-4.x.jar`, with JDK 17.

## Licence

MIT
