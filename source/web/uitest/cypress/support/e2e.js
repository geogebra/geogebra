// ***********************************************************
// This example support/index.js is processed and
// loaded automatically before your test files.
//
// This is a great place to put global configuration and
// behavior that modifies Cypress.
//
// You can change the location of this file or turn off
// automatically serving support files with the
// 'supportFile' configuration option.
//
// You can read more here:
// https://on.cypress.io/configuration
// ***********************************************************
import { addGeoGebraCommands } from '@geogebra/web-test-harness/commands';
import 'cypress-axe';
import './a11y.js';

addGeoGebraCommands();

beforeEach(cy.skipDialog)
afterEach(cy.setSaved)

Cypress.on('uncaught:exception', (err) => {
    return !err.toString().includes('Failed to register a ServiceWorker');
});
