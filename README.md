# Shopping Advisor (Work in Progress)

This project is currently a **work in progress**.

The goal is to create a shopping assistant that allows users to scan a product's barcode and retrieve:

- Product information
- AI-generated product summaries
- User reviews
- Price comparisons across different retailers

## Current Status

The current prototype is functional and can:

- Scan a product barcode
- Retrieve basic product information
- Query the OpenAI API to generate an AI-based description and summary of the scanned product

## Configuration

Before running the project, create a `local.properties` file in the project's root directory and add your OpenAI API key:

```properties
OPENAI_API_KEY=your_key_here
```

This file is intentionally excluded from version control and should **never** be committed to the repository.

## Project Status

Development is currently on hold.

The original objective was to provide reliable price comparisons and real user reviews. Unfortunately, the most valuable data sources for these features are not publicly accessible. Many commercial price databases are available only to retailers or authorized market operators, while high-quality review sources often restrict automated access.

The project will resume if suitable public APIs or data sources become available.

---

**Status:** 🚧 On Hold / Prototype
