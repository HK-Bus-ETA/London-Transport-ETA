isWasmSupported((wasmSupported) => {
    setDownloadAppSheetVisible(isAppleDevice(), !wasmSupported, undefined, wasmSupported);
});