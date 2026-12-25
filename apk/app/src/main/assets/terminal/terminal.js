const container = document.getElementById("terminal");
const terminal = new Terminal({
    cursorBlink: true,
    convertEol: false,
    fontFamily: "monospace",
    fontSize: 13,
    scrollback: 2500,
    theme: { background: "#101010", foreground: "#eeeeee", cursor: "#eeeeee" }
});
const fit = new FitAddon.FitAddon();
terminal.loadAddon(fit);
terminal.open(container);
terminal.onData(data => OpenFoldTerminal.input(data));
terminal.onResize(size => OpenFoldTerminal.resize(size.cols, size.rows));
container.addEventListener("pointerup", () => terminal.focus());
const observer = new ResizeObserver(() => fit.fit());
observer.observe(container);
window.openFoldWrite = data => terminal.write(data);
window.openFoldReset = () => terminal.reset();
fit.fit();
OpenFoldTerminal.resize(terminal.cols, terminal.rows);
OpenFoldTerminal.ready();
