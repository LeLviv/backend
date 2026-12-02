const MARKER = '<!-- naming-checks -->';
const WIKI_URL = 'https://github.com/LeLviv/.github/wiki/Fixing-Naming-Errors';

const faIcon = (pass, size = 16) => {
  const name = pass ? 'circle-check' : 'circle-xmark';
  const color = pass ? '2da44e' : 'cf222e';
  const alt = pass ? 'pass' : 'fail';
  return `![${alt}](https://api.iconify.design/fa6-solid/${name}.svg?color=%23${color}&height=${size})`;
};

async function runNamingChecks({ github, context, core, exec }) {
  const { HEAD_REF, PR_TITLE } = process.env;

  const run = (cmd, args, input) =>
    exec.getExecOutput(cmd, args, {
      ignoreReturnCode: true,
      silent: true,
      ...(input !== undefined && { input: Buffer.from(input, 'utf8') }),
    });

  const branchRes = await run('./.githooks/check-branch.sh', [HEAD_REF]);
  const titleRes = await run('./.githooks/commit-msg', ['-'], `${PR_TITLE}\n`);

  const errors = [
    branchRes.exitCode !== 0 && `**Branch:**\n\`\`\`text\n${branchRes.stderr.trim()}\n\`\`\``,
    titleRes.exitCode !== 0 && `**PR title:**\n\`\`\`text\n${titleRes.stderr.trim()}\n\`\`\``,
  ].filter(Boolean);

  const ok = errors.length === 0;
  const body = [
    MARKER,
    `### ${faIcon(ok, 20)} Naming checks ${ok ? 'passed' : 'failed'}`,
    '',
    `- ${faIcon(branchRes.exitCode === 0)} **Branch:** \`${HEAD_REF}\``,
    `- ${faIcon(titleRes.exitCode === 0)} **PR title:** \`${PR_TITLE}\``,
    ok
      ? ''
      : `\n<details>\n<summary>Details</summary>\n\n${errors.join('\n\n')}\n\n</details>\n\n[How to fix naming errors](${WIKI_URL})`,
  ]
    .filter((line, idx, arr) => !(line === '' && idx === arr.length - 1))
    .join('\n');

  await core.summary.addRaw(body).write();

  const { owner, repo } = context.repo;
  const issue_number = context.issue.number;
  const comments = await github.paginate(github.rest.issues.listComments, { owner, repo, issue_number });
  const existing = comments.find((c) => c.body?.includes(MARKER));

  if (!ok) {
    await (existing
      ? github.rest.issues.updateComment({ owner, repo, comment_id: existing.id, body })
      : github.rest.issues.createComment({ owner, repo, issue_number, body }));
    core.setFailed('Branch or PR title naming checks failed.');
  } else if (existing) {
    await github.rest.issues.deleteComment({ owner, repo, comment_id: existing.id });
  }
}

module.exports = runNamingChecks;
