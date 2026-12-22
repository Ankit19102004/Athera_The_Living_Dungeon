# Aethra Admin technology upgrade

## Updated stack
- .NET 10 LTS / C# 14
- ASP.NET Core Razor Pages
- EF Core 10 + Npgsql EF provider 10
- FluentValidation 12 (Application layer)
- Serilog (structured application logging)
- xUnit + ASP.NET Core WebApplicationFactory + SQLite test provider
- Bootstrap 5.3 UI

Package versions are centralized in `Directory.Packages.props`.

## Run locally
1. Install the .NET 10 SDK.
2. Set the PostgreSQL connection string using user-secrets or environment variables; do not commit credentials.
3. From this folder run `dotnet restore Aethra.Admin.sln`.
4. Run `dotnet run --project src/Aethra.Admin.Web`.
5. Run tests with `dotnet test Aethra.Admin.sln`.

The Web project is currently a UI starter and database connection shell. The dashboard metrics are placeholders.
Do not run EF migrations against the shared game database until the real `database/schema.sql` and table mappings
have been reviewed. The existing Data entities currently contain assumed table/column names.

## Important compatibility note
The project targets .NET 10 and EF Core 10. The machine used to prepare this upgrade did not have the .NET SDK installed,
so package restore and compilation could not be executed here. Run restore/build/tests locally and resolve any package
feed or SDK issues before merging.
