import {AV, AV_INPUTS, ENTER_EXPRESSION, SKIP_AV_ITEM_LABELS, SKIP_AV_TREE_ROLES} from '../../support/a11y.js';

const KNOWN_ITEM_ISSUES = {rules: {...SKIP_AV_TREE_ROLES, ...SKIP_AV_ITEM_LABELS}};

describe('Graphing linear notation accessibility test', () => {
    beforeEach(() => cy.openForA11y('graphing.html'));

    it("Empty algebra view has valid attributes", () => {
        cy.useLinearNotation();
        cy.get(AV).should('have.attr', 'aria-label', 'Algebra');
        cy.linearNotationInputRow().should('have.attr', 'aria-label', ENTER_EXPRESSION);
        cy.checkA11yIn(AV);
    });

    it("Different item types have valid attributes", () => {
        // booleans render as checkbox items even in linear notation
        cy.useLinearNotation('a=1+2\nf(x)=x^2\nA=(1,2)\nb=true');
        cy.window().should(win => {
            expect(win.ggbApplet.getObjectType('a')).to.equal('numeric');
            expect(win.ggbApplet.getObjectType('f')).to.equal('function');
            expect(win.ggbApplet.getObjectType('A')).to.equal('point');
            expect(win.ggbApplet.getObjectType('b')).to.equal('boolean');
        });
        cy.get(AV_INPUTS).should('have.length', 4);
        cy.get(`${AV} .checkboxElem`).should('have.length', 1);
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

    it("Input row label is restored after submitting", () => {
        cy.useLinearNotation();
        cy.linearNotationInputRow().type('a=1+2{enter}');
        cy.window().should(win => expect(win.ggbApplet.getValue('a')).to.equal(3));
        cy.get(AV_INPUTS).should('have.length', 2);
        cy.linearNotationInputRow().should('have.value', '')
            .and('have.attr', 'aria-label', ENTER_EXPRESSION);
        cy.checkA11yIn(AV, KNOWN_ITEM_ISSUES);
    });

    it("Invalid input keeps valid attributes", () => {
        cy.useLinearNotation();
        cy.linearNotationInputRow().type('1+/{enter}');
        cy.linearNotationInputRow().should('have.value', '1+/');
        cy.window().should(win => expect(win.ggbApplet.getAllObjectNames()).to.be.empty);
        cy.checkA11yIn(AV);
    });
});
