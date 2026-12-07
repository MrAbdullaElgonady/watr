// رقم إصدار تطبيق ويندوز لازم يمشي مع نفس رقم بناء أندرويد.
// قبل كده كان ثابت 1.0.0، فالملفات كانت بتنزل باسم Watr-Setup-1.0.0.exe في كل إصدار.
const fs = require('fs');
const path = require('path');

const pkgPath = path.join(__dirname, 'package.json');
const pkg = JSON.parse(fs.readFileSync(pkgPath, 'utf8'));

const explicit = (process.env.VERSION_NAME || '').trim().replace(/^v/, '');
const run = (process.env.GITHUB_RUN_NUMBER || '').trim();
const version = explicit || (run ? '1.0.' + run : pkg.version);

if (version && version !== pkg.version) {
  pkg.version = version;
  fs.writeFileSync(pkgPath, JSON.stringify(pkg, null, 2) + '\n');
  console.log('watr desktop version ->', version);
} else {
  console.log('watr desktop version stays', pkg.version);
}
