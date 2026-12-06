package local.bd2.costumes;

import android.os.ParcelFileDescriptor;

interface ICatalogService {
    String readFile(String bundlePath, in ParcelFileDescriptor destination) = 0;
    String replaceFile(String bundlePath, in ParcelFileDescriptor before, in ParcelFileDescriptor after, String fromHash, String toHash) = 1;
    void destroy() = 16777114;
}
