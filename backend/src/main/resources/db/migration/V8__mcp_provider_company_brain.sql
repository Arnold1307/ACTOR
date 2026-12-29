-- Das eigenstaendige Code-Wiki ist in company-brain aufgegangen (ADR-003).
-- Bestehende Verbindungen des alten Wiki-Anbieters zeigen kuenftig auf company-brain;
-- die Server-URL muss danach auf die company-brain-Instanz zeigen, daher wird der Test-Status zurueckgesetzt.
-- Der alte Enum-Wert muss hier als Datenwert stehen, sonst laesst sich der Bestand nicht umschreiben.
UPDATE mcp_connections
SET provider = 'COMPANY_BRAIN', last_tested_at = NULL, last_test_ok = NULL
WHERE provider = 'OPENWIKI';
