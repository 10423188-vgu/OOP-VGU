# Clothing Rental UI (3-Tier Java Swing Client)

## Architecture (3-Tier Model)
1. **Presentation Tier (`rental.ui`)**: `MainFrame`, `CatalogPanel`, `CheckoutPanel`, `LedgerPanel`, `AccountPanel`, `LoginDialog` (Java Swing).
2. **Application / Logic Tier (`rental.controller`)**: `RentalController`, `ApiClient`, `ApiException` (calls Backend REST API at `http://127.0.0.1:8080` using `HttpURLConnection` + `Gson`).
3. **Data / Backend Tier**: Untouched backend server (`src/app/http/ApiServer.java`) + PostgreSQL database.

## How to Run
1. Start the Backend API server from the project root (`.\dev.ps1` or `ApiServer`).
2. Double-click `ClothingRentalUI\Run-Windows.cmd` (requires JDK 17+).
