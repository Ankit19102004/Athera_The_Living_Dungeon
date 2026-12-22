using Aethra.Admin.Data;
using Microsoft.EntityFrameworkCore;
using Serilog;

var builder = WebApplication.CreateBuilder(args);

builder.Host.UseSerilog((context, configuration) => configuration
    .ReadFrom.Configuration(context.Configuration)
    .Enrich.FromLogContext()
    .WriteTo.Console());

builder.Services.AddRazorPages();

var connectionString = builder.Configuration.GetConnectionString("Aethra")
    ?? throw new InvalidOperationException("Connection string 'Aethra' is missing.");
builder.Services.AddDbContext<AdminDb>(options => options.UseNpgsql(connectionString));

var app = builder.Build();
if (!app.Environment.IsDevelopment())
{
    app.UseExceptionHandler("/Error");
    app.UseHsts();
}
app.UseHttpsRedirection();
app.UseStaticFiles();
app.UseRouting();
app.UseAuthorization();
app.MapRazorPages();
app.Run();

// Public partial Program enables WebApplicationFactory integration tests.
public partial class Program;
