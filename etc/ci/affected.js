// Nx affected works on files, so changed files are matched against the target inputs from nx.json instead
const fs = require('fs');
const { createProjectGraphAsync } = require('nx/src/devkit-exports');
const { readNxJson } = require('nx/src/config/nx-json');
const { filterUsingGlobPatterns, getTargetInputs } = require('nx/src/devkit-internals');

const [target, mode] = process.argv.slice(2);

(async () => {
    const projectGraph = await createProjectGraphAsync({ exitOnError: true });
    const nxJson = readNxJson();
    const moduleNames = Object.values(projectGraph.nodes)
        .filter((node) => node.data.root !== '.' && node.data.targets?.[target])
        .map((node) => node.name);

    if (mode === '--all') {
        console.log(moduleNames.join(' '));
        return;
    }

    const fileDataList = fs
        .readFileSync(0, 'utf8')
        .split('\n')
        .filter((file) => file.length > 0)
        .map((file) => ({ file, hash: '' }));

    const matches = (projectName, inputs) => {
        const root = projectGraph.nodes[projectName].data.root;
        const patterns = inputs.map((input) => input.replace('{projectRoot}', root).replace('{workspaceRoot}/', ''));
        return filterUsingGlobPatterns(root, fileDataList, patterns).length > 0;
    };

    const dependencyChanged = (projectName, dependencyInputs, visitedNames) =>
        (projectGraph.dependencies[projectName] ?? []).some(({ target: dependencyName }) => {
            if (!projectGraph.nodes[dependencyName] || visitedNames.has(dependencyName)) {
                return false;
            }
            visitedNames.add(dependencyName);
            return matches(dependencyName, dependencyInputs) || dependencyChanged(dependencyName, dependencyInputs, visitedNames);
        });

    const affectedNames = moduleNames.filter((moduleName) => {
        const { selfInputs, dependencyInputs } = getTargetInputs(nxJson, projectGraph.nodes[moduleName], target);
        return matches(moduleName, selfInputs) || dependencyChanged(moduleName, dependencyInputs, new Set());
    });

    console.log(affectedNames.join(' '));
})();
