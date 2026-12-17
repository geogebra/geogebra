export const AV = '.algebraView';
export const AV_INPUTS = `${AV} .AutoCompleteTextFieldW input`;
export const ENTER_EXPRESSION = 'Enter your equation or expression here.';

// TODO - remove once fixed: AlgebraViewW extends GWT Tree, which puts role="tree" on a hidden
// focus element, so the AV tree items (role="treeitem") have no tree parent
export const SKIP_AV_TREE_ROLES = {'aria-required-parent': {enabled: false}};
// TODO - remove once fixed: inputs of existing linear notation items have no label of their own,
// the label is on the wrapping composite focus element (role="status")
export const SKIP_AV_ITEM_LABELS = {label: {enabled: false}};

function logViolations(violations) {
    console.log(violations);
    const violationData = violations.map(
        ({id, impact, description, nodes}) => ({
            id,
            impact,
            description,
            nodes: nodes.length,
            targets: nodes.map(node => node.target.join(' ')).join(', ')
        })
    );
    cy.task('table', violationData);
}

/**
 * Opens an app page with default settings, the keyboard hidden and AXE injected.
 * @param {string} page HTML page relative to baseUrl
 */
Cypress.Commands.add('openForA11y', page => {
    cy.visit(page, {
        onBeforeLoad: win => {
            // do not restore state like the last used suite sub-app from earlier runs
            win.localStorage.clear();
            win.localStorage.setItem('keyboardwanted', 'false');
        }
    });
    cy.injectAxe();
    cy.get('body.application');
});

/**
 * Runs AXE on the given region, without the color contrast rule.
 * @param {string|Element|object|null} context AXE context (null = whole page)
 * @param {object} options cypress-axe options, e.g. includedImpacts
 */
Cypress.Commands.add('checkA11yIn', (context, options = {}) => {
    cy.checkA11y(context, {
        ...options,
        rules: {'color-contrast': {enabled: false}, ...options.rules}
    }, logViolations);
});

/**
 * Replaces the construction with an empty one in linear notation, then creates objects.
 * @param {string} commands commands separated by newlines
 */
Cypress.Commands.add('useLinearNotation', (commands = '') => {
    cy.window().then(win => {
        win.ggbApplet.setXML(
            '<geogebra format="5.0"><kernel><algebraStyle val="4"/></kernel></geogebra>');
        if (commands) {
            expect(win.ggbApplet.evalCommand(commands), 'commands succeeded').to.equal(true);
        }
    });
});

Cypress.Commands.add('linearNotationInputRow', () => cy.get(AV_INPUTS).last());
