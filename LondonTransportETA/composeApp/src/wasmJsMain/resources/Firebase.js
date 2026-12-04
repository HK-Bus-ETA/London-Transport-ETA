const firebaseConfig = {
    apiKey: "AIzaSyB9b3Jt0aP9sYRR5Xin_jCR6TmXTuVthFw",
    authDomain: "london-transport-eta.firebaseapp.com",
    projectId: "london-transport-eta",
    storageBucket: "london-transport-eta.firebasestorage.app",
    messagingSenderId: "221795859446",
    appId: "1:221795859446:web:766733ecd65273f1df25d7",
    measurementId: "G-KG1STDM1BE"
};
let firebaseAppInstance = null;
getFirebaseApp()?.analytics();

function getFirebaseApp() {
    if (firebaseAppInstance == null) {
        try {
            firebaseAppInstance = firebase.initializeApp(firebaseConfig);
        } catch (err) {
            console.log(err);
        }
    }
    return firebaseAppInstance;
}

function logFirebase(name, keyValues) {
    let parts = keyValues.split('\0');
    let obj = {};
    for (let i = 0; i < parts.length; i += 2) {
        obj[parts[i]] = parts[i + 1];
    }
    let firebaseApp = getFirebaseApp();
    if (firebaseApp != null) {
        firebaseApp.analytics().logEvent(name, obj);
    }
}