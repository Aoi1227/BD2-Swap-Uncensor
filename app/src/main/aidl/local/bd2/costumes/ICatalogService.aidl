package local.bd2.costumes;

import android.os.ParcelFileDescriptor;

interface ICatalogService {
    String readFile(String gameDirectory, String bundlePath, in ParcelFileDescriptor destination) = 0;
    String replaceFile(String gameDirectory, String bundlePath, in ParcelFileDescriptor before, in ParcelFileDescriptor after, String fromHash, String toHash) = 1;
    String[] findGameDirectories() = 2;
    String checkWrite(String gameDirectory, long growth) = 3;
    String[] findHostedDirectories(String host) = 4;
    void destroy() = 16777114;
}
