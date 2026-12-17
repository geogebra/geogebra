import {AV, AV_INPUTS, ENTER_EXPRESSION, SKIP_AV_ITEM_LABELS, SKIP_AV_TREE_ROLES} from '../../support/a11y.js';

const KNOWN_ITEM_ISSUES = {rules: {...SKIP_AV_TREE_ROLES, ...SKIP_AV_ITEM_LABELS}};

describe('Scientific calculator accessibility test', () => {
    beforeEach(() => cy.openForA11y('scientific.html'));

    it("Linear notation", () => {
        cy.useLinearNotation('a=1+2');
        for (let k = 0; k < 5; k++) {
            pressTab();
        }
        cy.press('\n');
        cy.get(AV_INPUTS).first().should("be.focused");
    });

    it("Default math editor has valid attributes", () => {
        cy.get(AV_INPUTS).should('not.exist');
        cy.get(`${AV} .avInputItem`).should('exist');
        cy.checkA11yIn(AV);
        cy.window().then(win => expect(win.ggbApplet.evalCommand('a=1+2')).to.equal(true));
        cy.get(`${AV} .avItem`).should('have.length', 1);
        cy.checkA11yIn(AV, {rules: SKIP_AV_TREE_ROLES});
    });

    it("Empty linear notation input has valid attributes", () => {
        cy.useLinearNotation();
        cy.get(AV).should('have.attr', 'aria-label', 'Algebra');
        cy.linearNotationInputRow().should('have.attr', 'aria-label', ENTER_EXPRESSION);
        cy.checkA11yIn(AV);
    });

    it("Linear notation items have valid attributes", () => {
        cy.useLinearNotation('a=1+2\nb=a*2');
        cy.get(AV_INPUTS).should('have.length', 3);
        cy.checkA11yIn(AV, KNOWN_ITEM_ISSUES);
    });

    it("Input row exposes the preview label while typing", () => {
        cy.useLinearNotation();
        cy.linearNotationInputRow().type('1+2');
        cy.linearNotationInputRow().should('have.attr', 'aria-label').and('match', /^=\s*3$/);
        cy.checkA11yIn(AV);
    });

    it("Editing an item keeps valid attributes", () => {
        cy.useLinearNotation('a=1+2');
        cy.get(AV_INPUTS).first().click().type('{end}0');
        // existing items show the preview in their output row, not in an aria-label
        cy.contains(`${AV} [data-test="algebraOutputRow1"] .avValue`, /^21$/)
            .should('be.visible');
        cy.checkA11yIn(AV, KNOWN_ITEM_ISSUES);
    });

    it("Invalid input keeps valid attributes", () => {
        cy.useLinearNotation();
        cy.linearNotationInputRow().type('1+/{enter}');
        cy.linearNotationInputRow().should('have.value', '1+/');
        cy.window().should(win => expect(win.ggbApplet.getAllObjectNames()).to.be.empty);
        cy.checkA11yIn(AV);
    });

    it("Table of values has valid attributes", () => {
        cy.get('.tabButton').contains('Table').click();
        cy.get('[role="dialog"]:visible').should('contain.text', 'Define functions')
            .then($dialog => cy.checkA11yIn($dialog[0]));
        cy.get('[role="dialog"]:visible').within(() => {
            cy.get('.mathInput').first().click();
            // the math editor receives keyboard events through a hidden textarea
            cy.get('.mathInput textarea').first().type('x^2', {force: true});
            cy.contains('button', /^OK$/).click();
        });
        cy.get('[role="dialog"]:visible').should('not.exist');
        cy.contains('.tvTable td', /^4$/).should('be.visible');
        cy.checkA11yIn('.tvTable');
    });

     function pressTab() {
     	cy.press(Cypress.Keyboard.Keys.TAB)
     }

     it("Scientific tabbing order by default", () => {
     	pressTab();
     	cy.get("[data-test='mainMenu']").should("be.focused");
     	pressTab();
     	cy.get("#logoID").should("be.focused");
     	pressTab();
     	cy.get("#settingsButton").should("be.focused");
     	pressTab();
     	cy.get("[data-test='fullscreenButton']").should("be.focused");
     	pressTab();
     	cy.wait(1000);
     	cy.get("#hiddenCopyPasteLatexArea0").should("be.focused");
     });
});
