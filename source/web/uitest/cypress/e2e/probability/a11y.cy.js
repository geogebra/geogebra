const DISTRIBUTION = '.distributionPanel';
const PROB = {include: [[DISTRIBUTION], ['.plotPanelOptions']]};
const RESULT_ROW = '.probabilityResultRow';
const MODE_RADIOS = `${DISTRIBUTION} .iconPanel[role="radiogroup"] [role="radio"]`;
const modeRadio = label => `${MODE_RADIOS}[aria-label="${label}"]`;
const DISTRIBUTION_DROPDOWN = `${DISTRIBUTION} .dropDown`;
const OPEN_DROPDOWN_POPUP = '.dropDownPopup.show';
const TABLE_SIDE_SHEET = '.probabilityTableSideSheet';

// fieldLabels: result row input fields, see PropertyView.ProbabilityResultRow
const MODES = [
    {
        radioLabel: 'Left Sided',
        rowLabel: 'Left sided probability',
        fieldLabels: ['Upper bound', 'Probability']
    },
    {
        radioLabel: 'Interval',
        rowLabel: 'Interval probability',
        fieldLabels: ['Lower bound', 'Upper bound']
    },
    {
        radioLabel: 'Two-tailed',
        rowLabel: 'Two-tailed probability',
        fieldLabels: ['Left upper bound', 'Right lower bound']
    },
    {
        radioLabel: 'Right Sided',
        rowLabel: 'Right sided probability',
        fieldLabels: ['Lower bound', 'Probability']
    }
];

describe('Probability calculator accessibility test', () => {
    beforeEach(() => {
        cy.openForA11y('calculator.html');
        cy.window().then(win => win.ggbApplet.switchCalculator('probability'));
        cy.get(DISTRIBUTION, {timeout: 20000}).should('be.visible');
    });

    it("Distribution view has valid attributes", () => {
        cy.get(DISTRIBUTION_DROPDOWN).first()
            .should('have.attr', 'aria-haspopup', 'listbox')
            .and('have.attr', 'aria-expanded', 'false');
        cy.get(MODE_RADIOS).should('have.length', MODES.length);
        cy.get(RESULT_ROW).should('have.attr', 'role', 'group');
        cy.checkA11yIn(PROB);
    });

    MODES.forEach(({radioLabel, rowLabel, fieldLabels}) => {
        it(`Result row has valid attributes in "${radioLabel}" mode`, () => {
            cy.get(modeRadio(radioLabel)).click();
            MODES.forEach(mode => {
                cy.get(modeRadio(mode.radioLabel))
                    .should('have.attr', 'aria-checked', String(mode.radioLabel === radioLabel));
            });
            cy.get(RESULT_ROW).should('have.attr', 'aria-label', rowLabel);
            cy.get(`${RESULT_ROW} textarea`).should($fields => {
                const labels = [...$fields].map(field => field.getAttribute('aria-label'));
                expect(labels).to.deep.equal(fieldLabels);
            });
            cy.checkA11yIn(PROB);
        });
    });

    it("Distribution dropdown and discrete distribution have valid attributes", () => {
        cy.get(DISTRIBUTION_DROPDOWN).first().as('dropdown').click();
        cy.get('@dropdown').should('have.attr', 'aria-expanded', 'true');
        cy.get(`${OPEN_DROPDOWN_POPUP} [role="listbox"]`).should('be.visible');
        cy.checkA11yIn(OPEN_DROPDOWN_POPUP);
        cy.contains(`${OPEN_DROPDOWN_POPUP} [role="option"]`, /^Binomial$/).click();
        cy.get('@dropdown').should('have.attr', 'aria-expanded', 'false');
        cy.get('.plotPanelOptions [aria-label="Table"]').click();
        cy.get(`${TABLE_SIDE_SHEET} .tvTable`).should('be.visible');
        cy.checkA11yIn(TABLE_SIDE_SHEET);
        cy.checkA11yIn(PROB);
    });
});
