
# Example project: Running IronPDF for Java in Docker

## Quick start

1. run `docker build . -t my-ironpdf`
2. run `docker run my-ironpdf`
3. Enjoy IronPDF!

## How it works

### Base Docker image.

In this Example we use `eclipse-temurin:21-jre-noble` which is Eclipse Temurin `JRE 21` + `Ubuntu 24.04`,
and `maven:3.9-eclipse-temurin-21` to build the JAR.

Run IronPDF on a supported JDK that still gets security updates, and rebuild your image when a new
patch release comes out. Do not use end-of-life JDKs (for example Java 18) or the deprecated Docker Hub
`openjdk` images.

You can use other base images that suit following requirements:

* A supported JRE 8+ with current security updates that matches your app minimum requirement.
* JDK 8+, (optional) if your want to build JAR file in docker.
* Maven (optional) or other compiler if your want to compile your code in docker.
* Required packages: IronPdf requires some packages to run and which packages depends on distro being used.
    * In this example we use Ubuntu 24.04 which requires:
      `libc6-dev` `libgtk2.0-0t64` `libnss3` `libatk-bridge2.0-0t64` `libx11-xcb1` `libxcb-dri3-0`  `libdrm-common`
      `libgbm1` `libasound2t64` `libxkbcommon-x11-0` `libxrender1` `libfontconfig1`
      `libxshmfence1` `xvfb` `libva-dev` and `libgdiplus`
      (Ubuntu 22.04 and Debian 12 use the names without `t64`: `libgtk2.0-0` `libatk-bridge2.0-0` `libasound2`)
      (some of this may have been included already in the base image)
    * For Centos 8, you will require:
      `glibc-devel` `nss` `at-spi2-atk` `libXcomposite` `libXrandr` `mesa-libgbm` `alsa-lib`
      `pango` `cups-libs` `libXdamage` `libxshmfence`
    * For other distros please visit https://ironpdf.com/docs/questions/linux/ to learn more information.
* Permission to read write and execute the binaries. (`chmod 777` may be needed)

### JAR file

We need an executable fat JAR (JAR file that includes all dependencies and is ready to execute) to run in docker.

To build a fat JAR with Maven please add the following plugins:
```xml
<plugins>
    <plugin>
        <!-- Build an executable JAR -->
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-jar-plugin</artifactId>
        <version>3.1.0</version>
        <configuration>
            <archive>
                <manifest>
                    <addClasspath>true</addClasspath>
                    <classpathPrefix>lib/</classpathPrefix>
                    <mainClass>org.example.Main</mainClass>
                </manifest>
            </archive>
        </configuration>
    </plugin>
    <plugin>
        <!-- Build fat Jar -->
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-shade-plugin</artifactId>
        <version>3.2.4</version>
        <executions>
            <execution>
                <phase>package</phase>
                <goals>
                    <goal>shade</goal>
                </goals>

                <!-- Required! for running IronPdf in Docker -->
                <configuration>
                    <transformers>
                        <transformer
                                implementation="org.apache.maven.plugins.shade.resource.ServicesResourceTransformer"/>
                    </transformers>
                </configuration>

            </execution>
        </executions>
    </plugin>
</plugins>
```

### Add JAR file to Docker
You can build a JAR file from POM inside docker with a build stage at the top of your docker file:
```dockerfile
FROM maven:3.9-eclipse-temurin-21 AS build
COPY src /home/app/src
COPY pom.xml /home/app
RUN mvn -f /home/app/pom.xml clean package

FROM eclipse-temurin:21-jre-noble
COPY --from=build /home/app/target/ironpdf-docker-example-1.0-SNAPSHOT.jar /home/app/target/ironpdf-docker-example-1.0-SNAPSHOT.jar
```
*Or* if you **already have a JAR file** you can just put it into the docker with:
```dockerfile
COPY ironpdf-docker-example-1.0-SNAPSHOT.jar /home/app/target/ironpdf-docker-example-1.0-SNAPSHOT.jar
```

#### Set entry point
```dockerfile
ENTRYPOINT ["java","-jar","/home/app/target/ironpdf-docker-example-1.0-SNAPSHOT.jar"]
```