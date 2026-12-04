const fs = require("fs");
const path = require("path");
const londonCatalogueDirectory = process.env.LONDON_CATALOGUE_DIR;
const localProperties = path.resolve(__dirname, "../../../../local.properties");
const configuredCatalogue = fs.existsSync(localProperties)
    ? fs.readFileSync(localProperties, "utf8").match(/^[ \t]*londonCatalogueBaseUrl[ \t]*[=:][ \t]*([^\r\n]*)/m)?.[1].trim()
    : undefined;
const londonCatalogueBaseUrl = process.env.LONDON_CATALOGUE_BASE_URL || configuredCatalogue;

config.devServer = {
    ...config.devServer,
    historyApiFallback: true
};

if (londonCatalogueDirectory) {
    const existingStatic = config.devServer.static;
    config.devServer.static = [
        ...(Array.isArray(existingStatic) ? existingStatic : existingStatic ? [existingStatic] : []),
        { directory: path.resolve(londonCatalogueDirectory), publicPath: "/data", watch: false }
    ];
} else if (londonCatalogueBaseUrl) {
    // Use the same host as the Android debug build without cross-origin requests from the browser.
    config.devServer.proxy = [
        ...(config.devServer.proxy || []),
        {
            context: ["/data/"],
            target: londonCatalogueBaseUrl,
            changeOrigin: true,
            pathRewrite: requestPath => requestPath.replace(/^\/data(?=\/)/, "")
        }
    ];
}
