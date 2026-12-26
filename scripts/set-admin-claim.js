/**
 * Script gan Firebase Custom Claims `role: "ADMIN"` mot cach an toan
 * bang Firebase Admin SDK (chi chay tren may ca nhan / backend tin cay).
 *
 * Cach dung:
 * 1. Cai Node.js (https://nodejs.org)
 * 2. Vao Firebase Console -> Project Settings -> Service accounts -> Generate new private key
 *    Luu file tai ve thanh: doan4/scripts/serviceAccountKey.json
 *    (KHONG commit file nay len GitHub - da duoc chan trong .gitignore)
 * 3. Mo terminal tai thu muc doan4/scripts/ va chay:
 *      npm init -y
 *      npm install firebase-admin
 *      node set-admin-claim.js <UID_CUA_ADMIN>
 * 4. Dang xuat va dang nhap lai tren app Android de nhan token moi co claim role="ADMIN".
 */

const admin = require("firebase-admin");
const path = require("path");

const uid = process.argv[2];
if (!uid) {
  console.error("Thieu UID. Cach dung: node set-admin-claim.js <UID_CUA_ADMIN>");
  process.exit(1);
}

const serviceAccountPath = path.join(__dirname, "serviceAccountKey.json");
const serviceAccount = require(serviceAccountPath);

admin.initializeApp({
  credential: admin.credential.cert(serviceAccount),
});

async function grantAdminRole(targetUid) {
  await admin.auth().setCustomUserClaims(targetUid, { role: "ADMIN" });

  await admin.firestore().collection("users").doc(targetUid).set(
    {
      role: "ADMIN",
      accountStatus: "ACTIVE",
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  const user = await admin.auth().getUser(targetUid);
  console.log(`Thanh cong! Da gan role="ADMIN" cho: ${user.email} (UID: ${user.uid})`);
  console.log("Custom claims hien tai:", user.customClaims);
  process.exit(0);
}

grantAdminRole(uid).catch((err) => {
  console.error("Loi khi gan quyen Admin:", err);
  process.exit(1);
});
