/** Terminal prompts: a plain question, and a hidden one for passwords and codes. */
import { stdin, stdout } from "node:process";
import { createInterface } from "node:readline/promises";

const requireTerminal = () => {
  if (!stdin.isTTY) {
    throw new Error(
      "This needs to ask a question, so run it in a terminal (not piped).",
    );
  }
};

export const ask = async (question: string): Promise<string> => {
  requireTerminal();
  const readline = createInterface({ input: stdin, output: stdout });
  try {
    return (await readline.question(question)).trim();
  } finally {
    readline.close();
  }
};

/** Reads a line without echoing it. Ctrl+C quits. */
export const askHidden = (question: string): Promise<string> => {
  requireTerminal();
  stdout.write(question);
  stdin.setRawMode(true);
  stdin.setEncoding("utf8");
  stdin.resume();
  return new Promise((resolve) => {
    let value = "";
    const done = () => {
      stdin.off("data", onData);
      stdin.setRawMode(false);
      stdin.pause();
      stdout.write("\n");
      resolve(value);
    };
    const onData = (chunk: string) => {
      for (const char of chunk) {
        if (char === "\r" || char === "\n") return done();
        if (char === "\u0003") {
          stdin.setRawMode(false);
          stdout.write("\n");
          process.exit(130);
        }
        if (char === "\u007f" || char === "\b") value = value.slice(0, -1);
        else value += char;
      }
    };
    stdin.on("data", onData);
  });
};
