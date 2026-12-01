#
# Use a supported JDK that still gets security updates. openjdk:18 is end of life
# and the Docker Hub "openjdk" images are deprecated.
#
# Option 1 : Build the Jar inside docker
# Build stage - you can skip this stage by copying a precompiled Jar instead (Option 2).
#
FROM maven:3.9-eclipse-temurin-21 AS build
COPY src /home/app/src
COPY pom.xml /home/app
RUN mvn -f /home/app/pom.xml clean package

#
# Run stage - Eclipse Temurin 21 JRE on Ubuntu 24.04 (noble)
#
FROM eclipse-temurin:21-jre-noble
COPY --from=build /home/app/target/ironpdf-docker-example-1.0-SNAPSHOT.jar /home/app/target/ironpdf-docker-example-1.0-SNAPSHOT.jar

#
# Option 2 : Build the Jar outside and copy to docker (remove the build stage and the COPY --from=build line above)
#COPY ironpdf-docker-example-1.0-SNAPSHOT.jar /home/app/target/ironpdf-docker-example-1.0-SNAPSHOT.jar
#

#
# Install required packages
# Which packages to install depends on which Linux distro is used
# For this example, we are using Ubuntu 24.04 (noble) so these packages are specific to this distro.
# Ubuntu 24.04 renamed some packages with a t64 suffix (for example libasound2t64 instead of libasound2).
# For information other distro's required packages please visit https://ironpdf.com/docs/questions/linux/
#
RUN apt-get update -y
RUN apt-get install -y libc6-dev libgtk2.0-0t64 libnss3 libatk-bridge2.0-0t64 libx11-xcb1 libxcb-dri3-0 libdrm-common libgbm1 libasound2t64 libxkbcommon-x11-0 libxrender1 libfontconfig1 libxshmfence1
RUN apt-get install -y gcc-9 g++-9
RUN update-alternatives --install /usr/bin/gcc gcc /usr/bin/gcc-9 90 --slave /usr/bin/g++ g++ /usr/bin/g++-9 --slave /usr/bin/gcov gcov /usr/bin/gcov-9
RUN apt-get install -y xvfb libva-dev libgdiplus

#
# Start the app
#
ENTRYPOINT ["java","-jar","/home/app/target/ironpdf-docker-example-1.0-SNAPSHOT.jar"]
