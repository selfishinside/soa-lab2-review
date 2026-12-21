import json
import zipfile
from pathlib import Path

source = Path(
    "mule-esb/target/mule-esb-1.0.0-SNAPSHOT-mule-application.jar"
)
target = Path(".runtime/lab4-mule/mule-esb-kernel.jar")

target.parent.mkdir(parents=True, exist_ok=True)

with zipfile.ZipFile(source) as src, \
     zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as dst:

    for item in src.infolist():
        data = src.read(item.filename)

        if item.filename == "META-INF/mule-artifact/mule-artifact.json":
            descriptor = json.loads(data)

            assert descriptor["requiredProduct"] == "MULE"
            assert descriptor["minMuleVersion"] == "4.12.0"

            resources = descriptor["classLoaderModelLoaderDescriptor"] \
                                  ["attributes"]["exportedResources"]

            for resource in [
                "tls/mule-server.p12",
                "tls/truststore.p12"
            ]:
                if resource not in resources:
                    resources.append(resource)

            data = json.dumps(descriptor, indent=2).encode("utf-8")

        elif item.filename == "META-INF/mule-artifact/artifact.ast":
            continue

        dst.writestr(item, data)

print("Prepared:", target)
